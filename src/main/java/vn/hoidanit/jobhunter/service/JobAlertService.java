package vn.hoidanit.jobhunter.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.hoidanit.jobhunter.domain.Job;
import vn.hoidanit.jobhunter.domain.JobAlertSend;
import vn.hoidanit.jobhunter.domain.Subscriber;
import vn.hoidanit.jobhunter.domain.User;
import vn.hoidanit.jobhunter.repository.JobAlertSendRepository;
import vn.hoidanit.jobhunter.repository.JobRepository;
import vn.hoidanit.jobhunter.repository.SubscriberRepository;
import vn.hoidanit.jobhunter.repository.UserRepository;
import vn.hoidanit.jobhunter.util.constant.AlertFrequencyEnum;
import vn.hoidanit.jobhunter.util.constant.WorkModeEnum;

/**
 * "New jobs for your skills" e-mail. Runs every morning; each subscriber is mailed on their own rhythm (daily, every 3
 * days, weekly) with at most {@link #MAX_JOBS} open postings that match one of their skills, their area, work modes and
 * minimum salary, published since their last e-mail. Nothing is sent when there are none.
 */
@Service
public class JobAlertService {

    private static final Logger log = LoggerFactory.getLogger(JobAlertService.class);
    static final int MAX_JOBS = 10;
    // the newest skill matches read per subscriber before the area / mode / salary filters run
    static final int CANDIDATES = 100;
    // the daily run starts a few seconds later each day; this keeps a "daily" subscriber due every morning
    static final Duration SLACK = Duration.ofHours(1);

    private final SubscriberRepository subscriberRepository;
    private final JobRepository jobRepository;
    private final EmailService emailService;
    private final JobAlertSendRepository sendRepository;

    @Value("${app.frontend-url:http://localhost:3000}")
    private String frontendUrl;

    // Where mail apps' one-click unsubscribe button posts to: must be reachable from the internet in production.
    @Value("${app.backend-url:http://localhost:8080}")
    private String backendUrl;

    private final UnsubscribeTokens unsubscribeTokens;
    private final UserRepository userRepository;
    private final TelegramService telegramService;

    public JobAlertService(SubscriberRepository subscriberRepository, JobRepository jobRepository, EmailService emailService,
            UnsubscribeTokens unsubscribeTokens, JobAlertSendRepository sendRepository, UserRepository userRepository,
            TelegramService telegramService) {
        this.userRepository = userRepository;
        this.telegramService = telegramService;
        this.sendRepository = sendRepository;
        this.unsubscribeTokens = unsubscribeTokens;
        this.subscriberRepository = subscriberRepository;
        this.jobRepository = jobRepository;
        this.emailService = emailService;
    }

    // Every day 08:00 Vietnam time by default; set app.job-alert.cron=- (JOB_ALERT_CRON=-) to switch the schedule off.
    @Scheduled(cron = "${app.job-alert.cron:0 0 8 * * *}", zone = "Asia/Ho_Chi_Minh")
    public void sendScheduled() {
        int sent = sendDigest();
        log.info("Job alert digest: {} e-mail(s) dispatched", sent);
    }

    /** Whether this subscriber's next e-mail is due: never sent, or a full interval (less {@link #SLACK}) ago. */
    static boolean due(Subscriber subscriber, Instant now) {
        Instant last = subscriber.getLastSentAt();
        return last == null || !last.isAfter(now.minus(interval(subscriber)).plus(SLACK));
    }

    private static Duration interval(Subscriber subscriber) {
        return (subscriber.getFrequency() == null ? AlertFrequencyEnum.WEEKLY : subscriber.getFrequency()).interval();
    }

    /** The subscriber's area, work modes and minimum salary; a posting without a salary ("Thỏa thuận") still counts. */
    static boolean matches(Subscriber subscriber, Job job) {
        if (subscriber.getLocation() != null && !subscriber.getLocation().equals(job.getLocation())) {
            return false;
        }
        List<WorkModeEnum> modes = subscriber.getWorkModes();
        if (modes != null && !modes.isEmpty() && !modes.contains(job.getWorkMode())) {
            return false;
        }
        Double min = subscriber.getMinSalary();
        if (min == null) {
            return true;
        }
        double top = Math.max(job.getSalary(), job.getSalaryMax() == null ? 0 : job.getSalaryMax());
        return top <= 0 || top >= min;
    }

    /** The last five alert e-mails sent to this address (newest first); empty when not subscribed. */
    @Transactional(readOnly = true)
    public List<JobAlertSend> history(String email) {
        Subscriber subscriber = this.subscriberRepository.findByEmail(email);
        return subscriber == null ? List.of() : this.sendRepository.findTop5BySubscriberIdOrderBySentAtDesc(subscriber.getId());
    }

    /** @return how many subscribers were e-mailed */
    @Transactional
    public int sendDigest() {
        Instant now = Instant.now();
        int sent = 0;
        for (Subscriber subscriber : this.subscriberRepository.findAllWithSkills()) {
            if (subscriber.getSkills() == null || subscriber.getSkills().isEmpty() || !due(subscriber, now)) {
                continue;
            }
            Instant since = subscriber.getLastSentAt() == null ? now.minus(interval(subscriber)) : subscriber.getLastSentAt();
            // ponytail: area / mode / salary are filtered in memory over the newest CANDIDATES skill matches; move them
            // into the query if a subscriber ever has more new matches than that between two e-mails
            List<Job> jobs = this.jobRepository.findAlertJobs(subscriber.getSkills(), now, since, PageRequest.of(0, CANDIDATES))
                    .stream().filter(job -> matches(subscriber, job)).limit(MAX_JOBS).toList();
            if (jobs.isEmpty()) {
                continue;
            }
            List<Map<String, Object>> rows = this.emailService.jobCards(jobs);
            String token = this.unsubscribeTokens.create(subscriber.getId());
            this.emailService.sendTemplate(subscriber.getEmail(), "Việc làm mới phù hợp với kỹ năng của bạn", "job-alert", Map.of(
                    "name", subscriber.getName() == null ? "bạn" : subscriber.getName(),
                    "jobs", rows,
                    "moreUrl", this.frontendUrl + "/job",
                    "unsubscribeUrl", this.frontendUrl + "/huy-nhan-tin?token=" + token,
                    "unsubscribeApiUrl", this.backendUrl + "/api/v1/subscribers/unsubscribe?token=" + token));
            User user = this.userRepository.findByEmail(subscriber.getEmail());
            if (user != null && user.getTelegramChatId() != null) {
                this.telegramService.send(user.getTelegramChatId(), TelegramService.digestText(jobs, this.frontendUrl));
            }
            subscriber.setLastSentAt(now);
            this.subscriberRepository.save(subscriber);
            this.sendRepository.save(new JobAlertSend(subscriber.getId(), now, jobs.size()));
            sent++;
        }
        return sent;
    }
}
