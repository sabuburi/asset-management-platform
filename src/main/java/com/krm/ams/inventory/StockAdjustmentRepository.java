package com.krm.ams.inventory;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StockAdjustmentRepository extends JpaRepository<StockAdjustment, Long> {

	@Query("select a from StockAdjustment a join fetch a.item join fetch a.location join fetch a.performedBy order by a.createdAt desc, a.id desc")
	List<StockAdjustment> findAllWithDetails();

	@Query("select a from StockAdjustment a join fetch a.item join fetch a.location join fetch a.performedBy where a.item.id = :itemId order by a.createdAt desc, a.id desc")
	List<StockAdjustment> findByItemIdWithDetails(@Param("itemId") Long itemId);

}
