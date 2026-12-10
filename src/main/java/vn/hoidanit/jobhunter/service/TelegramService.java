package vn.hoidanit.jobhunter.service;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.fasterxml.jackson.databind.JsonNode;

import vn.hoidanit.jobhunter.domain.Job;
import vn.hoidanit.jobhunter.domain.User;
import vn.hoidanit.jobhunter.repository.UserRepository;
import vn.hoidanit.jobhunter.util.SalaryText;
import vn.hoidanit.jobhunter.util.error.GatewayNotConfiguredException;

/**
 * Job alerts over Telegram. The candidate opens t.me/<bot>?start=<code>, presses Start, and the bot links that chat to
 * their account; from then on each alert e-mail is also sent to the chat. The bot reads its messages by polling, so it
 * needs no public URL. Everything is off until TELEGRAM_BOT_TOKEN and TELEGRAM_BOT_USERNAME are set.
 */
@Service
public class TelegramService {

    private static final Logger log = LoggerFactory.getLogger(TelegramService.class);
    // what Telegram allows in a /start parameter
    private static final Pattern CODE = Pattern.compile("[A-Za-z0-9_-]{16,64}");
    private static final SecureRandom RANDOM = new SecureRandom();

    @Value("${app.telegram.bot-token:}")
    private String botToken = "";
    @Value("${app.telegram.bot-username:}")
    private String botUsername = "";
    @Value("${app.telegram.api-url:https://api.telegram.org}")
    private String apiUrl = "https://api.telegram.org";

    private final RestClient client;
    private final UserRepository userRepository;
    // the next update to read; Telegram drops everything before it
    private long offset;

    public TelegramService(RestClient.Builder builder, UserRepository userRepository) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(8000);
        this.client = builder.requestFactory(factory).build();
        this.userRepository = userRepository;
    }

    public boolean isConfigured() {
        return !this.botToken.isBlank() && !this.botUsername.isBlank();
    }

    /** The bot link for this user, with a fresh one-time code that replaces any earlier one. */
    public String createLink(User user) {
        if (!isConfigured()) {
            throw new GatewayNotConfiguredException("Telegram Bot chưa được cấu hình.");
        }
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        String code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        user.setTelegramLinkToken(code);
        this.userRepository.save(user);
        return "https://t.me/" + this.botUsername + "?start=" + code;
    }

    public void unlink(User user) {
        user.setTelegramChatId(null);
        user.setTelegramLinkToken(null);
        this.userRepository.save(user);
    }

    @Scheduled(fixedDelayString = "${app.telegram.poll-ms:5000}")
    public void poll() {
        if (!isConfigured()) {
            return;
        }
        try {
            JsonNode body = this.client.get().uri(this.apiUrl + "/bot" + this.botToken + "/getUpdates?offset=" + this.offset)
                    .retrieve().body(JsonNode.class);
            for (JsonNode update : body == null ? List.<JsonNode>of() : body.path("result")) {
                this.offset = update.path("update_id").asLong() + 1;
                JsonNode message = update.path("message");
                String code = startCode(message.path("text").asText(""));
                if (code != null) {
                    link(code, message.path("chat").path("id").asLong());
                }
            }
        } catch (RestClientException e) {
            log.warn("Telegram poll failed: {}", hideToken(e.getMessage()));
        }
    }

    /** The code from "/start <code>", the message Telegram sends when the user presses Start on a bot link. */
    static String startCode(String text) {
        if (text == null || !text.startsWith("/start ")) {
            return null;
        }
        String code = text.substring("/start ".length()).trim();
        return CODE.matcher(code).matches() ? code : null;
    }

    /** @return whether the code belonged to a user, who is now linked to this chat */
    boolean link(String code, long chatId) {
        User user = this.userRepository.findByTelegramLinkToken(code);
        if (user == null) {
            send(chatId, "Liên kết này đã dùng hoặc không đúng. Hãy bấm lại \"Kết nối Telegram Bot\" trên trang hồ sơ.");
            return false;
        }
        user.setTelegramChatId(chatId);
        user.setTelegramLinkToken(null);
        this.userRepository.save(user);
        send(chatId, "Đã kết nối với tài khoản jobhunters của " + user.getName()
                + ". Việc làm mới phù hợp sẽ được gửi vào đây cùng lúc với email thông báo.");
        return true;
    }

    public void send(long chatId, String text) {
        if (!isConfigured()) {
            return;
        }
        try {
            this.client.post().uri(this.apiUrl + "/bot" + this.botToken + "/sendMessage")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("chat_id", chatId, "text", text, "disable_web_page_preview", true))
                    .retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            log.warn("Telegram send failed: {}", hideToken(e.getMessage()));
        }
    }

    /** The alert as one chat message: each job with company, salary and link. */
    static String digestText(List<Job> jobs, String frontendUrl) {
        StringBuilder text = new StringBuilder("Việc làm mới phù hợp với kỹ năng của bạn:\n");
        for (Job job : jobs) {
            text.append("\n• ").append(job.getName());
            if (job.getCompany() != null) {
                text.append(" · ").append(job.getCompany().getName());
            }
            text.append(" · ").append(SalaryText.format(job.getSalary(), job.getSalaryMax()))
                    .append('\n').append(frontendUrl).append("/job/").append(job.getId()).append('\n');
        }
        return text.append("\nXem thêm: ").append(frontendUrl).append("/job").toString();
    }

    // error messages carry the request URL, which holds the bot token
    private String hideToken(String message) {
        return message == null || this.botToken.isBlank() ? message : message.replace(this.botToken, "***");
    }
}
