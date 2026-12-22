package com.krm.ams.catalog;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ItemRepository extends JpaRepository<Item, Long> {

	Optional<Item> findByNameIgnoreCase(String name);

	boolean existsByNameIgnoreCase(String name);

	List<Item> findAllByOrderByNameAsc();

	List<Item> findAllByActiveTrueOrderByNameAsc();

	List<Item> findAllByCategoryIdOrderByNameAsc(Long categoryId);

}
