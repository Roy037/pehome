package vn.hoidanit.jobhunter.util.constant;

import java.time.Duration;

public enum AlertFrequencyEnum {
    DAILY(1), EVERY_3_DAYS(3), WEEKLY(7);

    private final int days;

    AlertFrequencyEnum(int days) {
        this.days = days;
    }

    public Duration interval() {
        return Duration.ofDays(this.days);
    }
}
