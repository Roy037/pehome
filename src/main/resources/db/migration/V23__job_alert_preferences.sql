-- Job alert preferences (area, work modes, minimum salary, how often) and a log of the e-mails sent.
ALTER TABLE subscribers
    ADD COLUMN location VARCHAR(50) NULL,
    ADD COLUMN work_modes VARCHAR(50) NULL,
    ADD COLUMN min_salary DOUBLE NULL,
    ADD COLUMN frequency VARCHAR(20) NOT NULL DEFAULT 'WEEKLY',
    ADD COLUMN last_sent_at DATETIME(6) NULL;

CREATE TABLE job_alert_sends (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    subscriber_id BIGINT NOT NULL,
    sent_at DATETIME(6) NOT NULL,
    job_count INT NOT NULL,
    CONSTRAINT fk_job_alert_sends_subscriber FOREIGN KEY (subscriber_id) REFERENCES subscribers (id) ON DELETE CASCADE,
    INDEX idx_job_alert_sends_subscriber (subscriber_id, sent_at)
);
