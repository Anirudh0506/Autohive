package com.autohive.bookings.service;

import com.autohive.rentals.repo.AvailabilityStore;
import java.time.Clock;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Frees vehicles whose payment hold ran out. Correctness never depends on this job's timing: searches and new bookings already
 * ignore expired holds, and a booking request releases expired holds for its vehicle under the vehicle lock.
 */
@Slf4j
@Component
@EnableScheduling
@ConditionalOnProperty(name = "autohive.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class BookingExpiryJob {

    private final AvailabilityStore availability;
    private final Clock clock;

    public BookingExpiryJob(AvailabilityStore availability, Clock clock) {
        this.availability = availability;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "PT30S", initialDelayString = "PT30S")
    @Transactional
    public void expireHolds() {
        int n = availability.expireHolds(clock.instant());
        if (n > 0) {
            log.info("Expired {} unpaid booking hold(s)", n);
        }
    }
}
