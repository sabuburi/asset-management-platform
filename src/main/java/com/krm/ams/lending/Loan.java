package com.krm.ams.lending;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.krm.ams.identity.User;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/**
 * A borrowing event by one borrower. Overdue status is derived from
 * {@code dueAt} and the loan status rather than stored.
 */
@Entity
@Table(name = "loans")
public class Loan {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "borrower_id", nullable = false)
	private User borrower;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private LoanStatus status;

	@Column(name = "borrowed_at", nullable = false)
	private Instant borrowedAt;

	@Column(name = "due_at", nullable = false)
	private Instant dueAt;

	@Column(name = "returned_at")
	private Instant returnedAt;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "created_by", nullable = false)
	private User createdBy;

	@Column(length = 1000)
	private String notes;

	@OneToMany(mappedBy = "loan", cascade = CascadeType.ALL, orphanRemoval = true)
	private List<LoanLine> lines = new ArrayList<>();

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected Loan() {
		// for JPA
	}

	public Loan(User borrower, User createdBy, Instant borrowedAt, Instant dueAt, String notes) {
		this.borrower = borrower;
		this.createdBy = createdBy;
		this.borrowedAt = borrowedAt;
		this.dueAt = dueAt;
		this.notes = notes;
		this.status = LoanStatus.ACTIVE;
	}

	@PrePersist
	void onCreate() {
		Instant now = Instant.now();
		this.createdAt = now;
		this.updatedAt = now;
	}

	@PreUpdate
	void onUpdate() {
		this.updatedAt = Instant.now();
	}

	public void addLine(LoanLine line) {
		lines.add(line);
	}

	/** True when the loan is still open and its due date has passed. */
	public boolean isOverdue(Instant now) {
		return (status == LoanStatus.ACTIVE || status == LoanStatus.PARTIALLY_RETURNED)
				&& dueAt.isBefore(now);
	}

	public boolean isFullyReturned() {
		return lines.stream().allMatch(LoanLine::isFullyReturned);
	}

	void refreshReturnState(Instant now) {
		if (status == LoanStatus.RETURNED) {
			throw new IllegalStateException("Loan " + id + " is already fully returned");
		}
		if (isFullyReturned()) {
			this.status = LoanStatus.RETURNED;
			this.returnedAt = now;
		}
		else {
			this.status = LoanStatus.PARTIALLY_RETURNED;
		}
	}

	public Long getId() {
		return id;
	}

	public User getBorrower() {
		return borrower;
	}

	public LoanStatus getStatus() {
		return status;
	}

	public Instant getBorrowedAt() {
		return borrowedAt;
	}

	public Instant getDueAt() {
		return dueAt;
	}

	public Instant getReturnedAt() {
		return returnedAt;
	}

	public User getCreatedBy() {
		return createdBy;
	}

	public String getNotes() {
		return notes;
	}

	public List<LoanLine> getLines() {
		return Collections.unmodifiableList(lines);
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

}
