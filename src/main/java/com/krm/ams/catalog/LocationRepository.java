package com.krm.ams.catalog;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface LocationRepository extends JpaRepository<Location, Long> {

	Optional<Location> findByCodeIgnoreCase(String code);

	boolean existsByCodeIgnoreCase(String code);

	List<Location> findAllByOrderByCodeAsc();

}
