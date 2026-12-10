package vn.hoidanit.jobhunter.domain;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One job alert e-mail that went out: the "recent sends" list in the candidate's e-mail tab. */
@Entity
@Table(name = "job_alert_sends")
@Getter
@Setter
@NoArgsConstructor
public class JobAlertSend {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    private long subscriberId;
    private Instant sentAt;
    private int jobCount;

    public JobAlertSend(long subscriberId, Instant sentAt, int jobCount) {
        this.subscriberId = subscriberId;
        this.sentAt = sentAt;
        this.jobCount = jobCount;
    }
}
