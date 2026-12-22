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

	@Query("select r from Reservation r join fetch r.requester join fetch r.item left join fetch r.location left join fetch r.decidedBy where r.id = :id")
	Optional<Reservation> findByIdWithDetails(@Param("id") Long id);

	@Query("select r from Reservation r join fetch r.requester join fetch r.item left join fetch r.location left join fetch r.decidedBy where r.requester.id = :requesterId order by r.createdAt desc, r.id desc")
	List<Reservation> findByRequesterIdWithDetails(@Param("requesterId") Long requesterId);

	@Query("select r from Reservation r join fetch r.requester join fetch r.item left join fetch r.location left join fetch r.decidedBy where r.status = :status order by r.createdAt desc, r.id desc")
	List<Reservation> findByStatusWithDetails(@Param("status") ReservationStatus status);

	List<Reservation> findByStatusAndDesiredUntilBefore(ReservationStatus status, Instant cutoff);

}
