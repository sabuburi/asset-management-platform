package com.krm.ams.catalog;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ItemRepository extends JpaRepository<Item, Long> {

	Optional<Item> findByNameIgnoreCase(String name);

	boolean existsByNameIgnoreCase(String name);

	@EntityGraph(attributePaths = "category")
	Optional<Item> findWithCategoryById(Long id);

	@EntityGraph(attributePaths = "category")
	List<Item> findAllByOrderByNameAsc();

	@EntityGraph(attributePaths = "category")
	List<Item> findAllByActiveTrueOrderByNameAsc();

	@EntityGraph(attributePaths = "category")
	List<Item> findAllByCategoryIdOrderByNameAsc(Long categoryId);

}
