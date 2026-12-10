package vn.hoidanit.jobhunter.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;

import com.sun.net.httpserver.HttpServer;

import vn.hoidanit.jobhunter.domain.Company;
import vn.hoidanit.jobhunter.domain.Job;
import vn.hoidanit.jobhunter.domain.User;
import vn.hoidanit.jobhunter.repository.UserRepository;
import vn.hoidanit.jobhunter.util.error.GatewayNotConfiguredException;

class TelegramServiceTests {
    private static final String CODE = "AbCdEfGhIjKlMnOpQrStUvWx-_12";

    private final UserRepository users = mock(UserRepository.class);

    private TelegramService service(String apiUrl) {
        TelegramService service = new TelegramService(RestClient.builder(), this.users);
        ReflectionTestUtils.setField(service, "botToken", "123:test-token");
        ReflectionTestUtils.setField(service, "botUsername", "jobhunters_test_bot");
        ReflectionTestUtils.setField(service, "apiUrl", apiUrl);
        return service;
    }

    @Test
    void readsOnlyAWellFormedStartCode() {
        assertEquals(CODE, TelegramService.startCode("/start " + CODE));
        assertNull(TelegramService.startCode("/start"));
        assertNull(TelegramService.startCode("/start short"));
        assertNull(TelegramService.startCode("/start bad code with spaces"));
        assertNull(TelegramService.startCode("hello " + CODE));
        assertNull(TelegramService.startCode(null));
    }

    @Test
    void linkNeedsABotAndHandsOutAFreshCode() {
        User user = new User();
        TelegramService off = new TelegramService(RestClient.builder(), this.users);
        assertFalse(off.isConfigured());
        assertThrows(GatewayNotConfiguredException.class, () -> off.createLink(user));

        String url = service("http://127.0.0.1:1").createLink(user);
        assertTrue(url.startsWith("https://t.me/jobhunters_test_bot?start="));
        String code = url.substring(url.indexOf('=') + 1);
        assertEquals(code, user.getTelegramLinkToken());
        assertEquals(code, TelegramService.startCode("/start " + code));
        verify(this.users).save(user);
    }

    @Test
    void pollLinksTheChatThatPressedStartAndMovesTheOffset() throws Exception {
        List<String> requests = new CopyOnWriteArrayList<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            requests.add(exchange.getRequestURI() + " " + body);
            String reply = exchange.getRequestURI().getPath().endsWith("/getUpdates")
                    ? "{\"ok\":true,\"result\":[{\"update_id\":700,\"message\":{\"text\":\"/start " + CODE
                            + "\",\"chat\":{\"id\":4242}}}]}"
                    : "{\"ok\":true}";
            byte[] bytes = reply.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        try {
            User user = new User();
            user.setName("Trần Minh Khoa");
            user.setTelegramLinkToken(CODE);
            when(this.users.findByTelegramLinkToken(CODE)).thenReturn(user);
            TelegramService service = service("http://127.0.0.1:" + server.getAddress().getPort());

            service.poll();
            assertEquals(4242L, user.getTelegramChatId());
            assertNull(user.getTelegramLinkToken(), "the code works once");
            verify(this.users).save(user);
            assertTrue(requests.get(0).startsWith("/bot123:test-token/getUpdates?offset=0"));
            assertTrue(requests.get(1).startsWith("/bot123:test-token/sendMessage"));
            assertTrue(requests.get(1).contains("\"chat_id\":4242"));

            service.poll();
            assertTrue(requests.get(2).startsWith("/bot123:test-token/getUpdates?offset=701"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void digestListsEachJobWithItsLink() {
        Company company = new Company();
        company.setName("Cốc Cốc");
        Job job = new Job();
        job.setId(438);
        job.setName("Rust Engineer");
        job.setCompany(company);
        job.setSalary(50_000_000);
        job.setSalaryMax(80_000_000d);

        String text = TelegramService.digestText(List.of(job), "http://localhost:3000");
        assertTrue(text.contains("• Rust Engineer · Cốc Cốc · 50 – 80 triệu đ"));
        assertTrue(text.contains("http://localhost:3000/job/438"));
        assertTrue(text.endsWith("Xem thêm: http://localhost:3000/job"));
    }
}
