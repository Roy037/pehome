package vn.hoidanit.jobhunter.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import vn.hoidanit.jobhunter.domain.Job;
import vn.hoidanit.jobhunter.domain.Subscriber;
import vn.hoidanit.jobhunter.util.constant.AlertFrequencyEnum;
import vn.hoidanit.jobhunter.util.constant.WorkModeEnum;

class JobAlertPreferencesTests {
    final Instant now = Instant.parse("2026-12-08T01:00:00Z");

    Job job(String location, WorkModeEnum mode, double salary, Double salaryMax) {
        Job job = new Job();
        job.setLocation(location);
        job.setWorkMode(mode);
        job.setSalary(salary);
        job.setSalaryMax(salaryMax);
        return job;
    }

    @Test
    void aSubscriberWithNoPreferencesGetsEveryMatch() {
        assertTrue(JobAlertService.matches(new Subscriber(), job("HANOI", WorkModeEnum.ONSITE, 10_000_000, null)));
    }

    @Test
    void areaWorkModeAndMinimumSalaryNarrowTheJobs() {
        Subscriber subscriber = new Subscriber();
        subscriber.setLocation("HOCHIMINH");
        subscriber.setWorkModes(List.of(WorkModeEnum.HYBRID, WorkModeEnum.REMOTE));
        subscriber.setMinSalary(20_000_000d);

        assertTrue(JobAlertService.matches(subscriber, job("HOCHIMINH", WorkModeEnum.HYBRID, 15_000_000, 25_000_000d)));
        assertFalse(JobAlertService.matches(subscriber, job("HANOI", WorkModeEnum.HYBRID, 30_000_000, null)));
        assertFalse(JobAlertService.matches(subscriber, job("HOCHIMINH", WorkModeEnum.ONSITE, 30_000_000, null)));
        assertFalse(JobAlertService.matches(subscriber, job("HOCHIMINH", WorkModeEnum.REMOTE, 12_000_000, 18_000_000d)));
        // "Thỏa thuận" (no salary given) is not ruled out by a minimum
        assertTrue(JobAlertService.matches(subscriber, job("HOCHIMINH", WorkModeEnum.REMOTE, 0, null)));
    }

    @Test
    void eachSubscriberIsMailedOnTheirOwnRhythm() {
        Subscriber daily = new Subscriber();
        daily.setFrequency(AlertFrequencyEnum.DAILY);
        assertTrue(JobAlertService.due(daily, now));

        // yesterday's run finished a few seconds after today's starts: still due
        daily.setLastSentAt(now.minus(Duration.ofDays(1)).plusSeconds(5));
        assertTrue(JobAlertService.due(daily, now));
        daily.setLastSentAt(now.minus(Duration.ofHours(3)));
        assertFalse(JobAlertService.due(daily, now));

        Subscriber everyThreeDays = new Subscriber();
        everyThreeDays.setFrequency(AlertFrequencyEnum.EVERY_3_DAYS);
        everyThreeDays.setLastSentAt(now.minus(Duration.ofDays(2)));
        assertFalse(JobAlertService.due(everyThreeDays, now));
        everyThreeDays.setLastSentAt(now.minus(Duration.ofDays(3)));
        assertTrue(JobAlertService.due(everyThreeDays, now));

        // rows from before frequencies existed behave as weekly
        Subscriber legacy = new Subscriber();
        legacy.setLastSentAt(now.minus(Duration.ofDays(6)));
        assertFalse(JobAlertService.due(legacy, now));
    }

    @Test
    void anUpdateThatLeavesPreferencesOutKeepsThem() {
        Subscriber stored = new Subscriber();
        stored.setLocation("HANOI");
        stored.setWorkModes(List.of(WorkModeEnum.REMOTE));
        stored.setMinSalary(20_000_000d);
        stored.setFrequency(AlertFrequencyEnum.DAILY);

        SubscriberService.applyPreferences(stored, new Subscriber());

        assertEquals("HANOI", stored.getLocation());
        assertEquals(List.of(WorkModeEnum.REMOTE), stored.getWorkModes());
        assertEquals(20_000_000d, stored.getMinSalary());
        assertEquals(AlertFrequencyEnum.DAILY, stored.getFrequency());

        Subscriber cleared = new Subscriber();
        cleared.setLocation(" ");
        cleared.setWorkModes(List.of());
        cleared.setMinSalary(0d);
        SubscriberService.applyPreferences(stored, cleared);

        assertNull(stored.getLocation());
        assertTrue(stored.getWorkModes().isEmpty());
        assertNull(stored.getMinSalary());
    }
}
