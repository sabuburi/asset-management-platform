package com.krm.ams.lending;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select r from Reservation r where r.id = :id")
	Optional<Reservation> findByIdForUpdate(@Param("id") Long id);

	List<Reservation> findByRequesterIdOrderByCreatedAtDesc(Long requesterId);

	List<Reservation> findByStatusOrderByCreatedAtDesc(ReservationStatus status);

	List<Reservation> findByStatusAndDesiredUntilBefore(ReservationStatus status, Instant cutoff);

}
