package com.krm.ams.inventory;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface StockEntryRepository extends JpaRepository<StockEntry, Long> {

	Optional<StockEntry> findByItemIdAndLocationId(Long itemId, Long locationId);

	@Query("select s from StockEntry s join fetch s.item join fetch s.location where s.item.id = :itemId and s.location.id = :locationId")
	Optional<StockEntry> findByItemIdAndLocationIdWithDetails(@Param("itemId") Long itemId,
			@Param("locationId") Long locationId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select s from StockEntry s where s.item.id = :itemId and s.location.id = :locationId")
	Optional<StockEntry> findByItemAndLocationForUpdate(@Param("itemId") Long itemId, @Param("locationId") Long locationId);

	@Query("select s from StockEntry s join fetch s.item join fetch s.location order by s.item.name asc, s.location.code asc")
	List<StockEntry> findAllWithDetails();

	@Query("select s from StockEntry s join fetch s.item join fetch s.location where s.item.id = :itemId order by s.location.code asc")
	List<StockEntry> findByItemIdWithDetails(@Param("itemId") Long itemId);

}
