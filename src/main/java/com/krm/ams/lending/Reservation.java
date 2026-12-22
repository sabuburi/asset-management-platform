package com.krm.ams.lending;

import java.time.Instant;

import com.krm.ams.catalog.Item;
import com.krm.ams.catalog.Location;
import com.krm.ams.identity.User;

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
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/**
 * A student's request to borrow an item over a date range, approved by staff.
 * Stock is held ({@code reserved}) only while the reservation is APPROVED.
 */
@Entity
@Table(name = "reservations")
public class Reservation {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "requester_id", nullable = false)
	private User requester;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "item_id", nullable = false)
	private Item item;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "location_id")
	private Location location;

	@Column(nullable = false)
	private int quantity;

	@Column(name = "desired_from", nullable = false)
	private Instant desiredFrom;

	@Column(name = "desired_until", nullable = false)
	private Instant desiredUntil;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private ReservationStatus status;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "decided_by")
	private User decidedBy;

	@Column(name = "decided_at")
	private Instant decidedAt;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected Reservation() {
		// for JPA
	}

	public Reservation(User requester, Item item, int quantity, Instant desiredFrom, Instant desiredUntil) {
		if (quantity <= 0) {
			throw new IllegalArgumentException("Quantity must be positive");
		}
		if (desiredFrom == null || desiredUntil == null || !desiredUntil.isAfter(desiredFrom)) {
			throw new IllegalArgumentException("desiredUntil must be after desiredFrom");
		}
		this.requester = requester;
		this.item = item;
		this.quantity = quantity;
		this.desiredFrom = desiredFrom;
		this.desiredUntil = desiredUntil;
		this.status = ReservationStatus.PENDING;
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

	public void approve(Location approvedLocation, User staff, Instant now) {
		requireStatus(ReservationStatus.PENDING);
		if (approvedLocation == null) {
			throw new IllegalArgumentException("A storage location is required for approval");
		}
		this.location = approvedLocation;
		this.status = ReservationStatus.APPROVED;
		this.decidedBy = staff;
		this.decidedAt = now;
	}

	public void reject(User staff, Instant now) {
		requireStatus(ReservationStatus.PENDING);
		this.status = ReservationStatus.REJECTED;
		this.decidedBy = staff;
		this.decidedAt = now;
	}

	public void cancel() {
		if (status != ReservationStatus.PENDING && status != ReservationStatus.APPROVED) {
			throw new IllegalStateException("Reservation cannot be cancelled from status " + status);
		}
		this.status = ReservationStatus.CANCELLED;
	}

	public void fulfill() {
		requireStatus(ReservationStatus.APPROVED);
		this.status = ReservationStatus.FULFILLED;
	}

	public void expire() {
		requireStatus(ReservationStatus.APPROVED);
		this.status = ReservationStatus.EXPIRED;
	}

	private void requireStatus(ReservationStatus expected) {
		if (status != expected) {
			throw new IllegalStateException("Reservation must be " + expected + " but is " + status);
		}
	}

	public Long getId() {
		return id;
	}

	public User getRequester() {
		return requester;
	}

	public Item getItem() {
		return item;
	}

	public Location getLocation() {
		return location;
	}

	public int getQuantity() {
		return quantity;
	}

	public Instant getDesiredFrom() {
		return desiredFrom;
	}

	public Instant getDesiredUntil() {
		return desiredUntil;
	}

	public ReservationStatus getStatus() {
		return status;
	}

	public User getDecidedBy() {
		return decidedBy;
	}

	public Instant getDecidedAt() {
		return decidedAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

}
