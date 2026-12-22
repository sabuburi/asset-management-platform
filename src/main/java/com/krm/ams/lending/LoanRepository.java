package com.krm.ams.lending;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface LoanRepository extends JpaRepository<Loan, Long> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select l from Loan l where l.id = :id")
	Optional<Loan> findByIdForUpdate(@Param("id") Long id);

	@Query("select distinct l from Loan l left join fetch l.lines ll left join fetch ll.item left join fetch ll.location join fetch l.borrower join fetch l.createdBy where l.id = :id")
	Optional<Loan> findByIdWithLines(@Param("id") Long id);

	@Query("select distinct l from Loan l join fetch l.lines ll join fetch ll.item join fetch ll.location join fetch l.borrower join fetch l.createdBy order by l.borrowedAt desc")
	List<Loan> findAllWithLines();

	@Query("select distinct l from Loan l join fetch l.lines ll join fetch ll.item join fetch ll.location join fetch l.borrower join fetch l.createdBy where l.borrower.id = :borrowerId order by l.borrowedAt desc")
	List<Loan> findByBorrowerIdWithLines(@Param("borrowerId") Long borrowerId);

	@Query("select distinct l from Loan l join fetch l.lines ll join fetch ll.item join fetch ll.location join fetch l.borrower join fetch l.createdBy where l.status in :statuses order by l.dueAt asc")
	List<Loan> findByStatusInWithLines(@Param("statuses") Collection<LoanStatus> statuses);

	@Query("select distinct l from Loan l join fetch l.lines ll join fetch ll.item join fetch ll.location join fetch l.borrower join fetch l.createdBy where l.status in :statuses and l.dueAt < :now order by l.dueAt asc")
	List<Loan> findOverdueWithLines(@Param("statuses") Collection<LoanStatus> statuses, @Param("now") Instant now);

}
