package com.krm.ams.inventory;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StockAdjustmentRepository extends JpaRepository<StockAdjustment, Long> {

	List<StockAdjustment> findAllByOrderByCreatedAtDesc();

	List<StockAdjustment> findByItemIdOrderByCreatedAtDesc(Long itemId);

}
