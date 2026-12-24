package vn.hoidanit.jobhunter.util.constant;

import java.time.Duration;

public enum AlertFrequencyEnum {
    DAILY(1, "08:00 mỗi ngày"), EVERY_3_DAYS(3, "08:00, 3 ngày một lần"), WEEKLY(7, "08:00, mỗi tuần một lần");

    private final int days;
    private final String label;

    AlertFrequencyEnum(int days, String label) {
        this.days = days;
        this.label = label;
    }

    public String label() {
        return this.label;
    }

    public Duration interval() {
        return Duration.ofDays(this.days);
    }
}
