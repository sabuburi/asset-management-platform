package com.krm.ams.lending;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Periodically expires APPROVED reservations whose holding period has passed,
 * releasing their reserved stock. Disable with
 * {@code app.jobs.expire-reservations.enabled=false}.
 */
@Component
@ConditionalOnProperty(name = "app.jobs.expire-reservations.enabled", havingValue = "true", matchIfMissing = true)
public class ReservationExpiryJob {

	private static final Logger log = LoggerFactory.getLogger(ReservationExpiryJob.class);

	private final LendingService lending;

	public ReservationExpiryJob(LendingService lending) {
		this.lending = lending;
	}

	@Scheduled(fixedDelayString = "${app.jobs.expire-reservations.fixed-delay-ms:3600000}",
			initialDelayString = "${app.jobs.expire-reservations.initial-delay-ms:60000}")
	public void expireReservations() {
		try {
			int expired = lending.expireReservations();
			if (expired > 0) {
				log.info("Expired {} approved reservation(s) and released reserved stock", expired);
			}
		}
		catch (RuntimeException ex) {
			log.error("Failed to expire approved reservations", ex);
		}
	}

}
