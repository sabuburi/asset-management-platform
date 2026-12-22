package com.krm.ams.inventory;

import java.time.Instant;

import com.krm.ams.catalog.Item;
import com.krm.ams.catalog.Location;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * Quantity of one item at one storage location.
 *
 * Invariant: reserved + onLoan <= onHand, so available() is never negative.
 */
@Entity
@Table(name = "stock_entries")
public class StockEntry {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "item_id", nullable = false)
	private Item item;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "location_id", nullable = false)
	private Location location;

	@Column(name = "on_hand", nullable = false)
	private int onHand;

	@Column(nullable = false)
	private int reserved;

	@Column(name = "on_loan", nullable = false)
	private int onLoan;

	@Version
	@Column(nullable = false)
	private long version;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected StockEntry() {
		// for JPA
	}

	public StockEntry(Item item, Location location) {
		this.item = item;
		this.location = location;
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

	/** Units that can still be reserved or lent out. */
	public int available() {
		return onHand - reserved - onLoan;
	}

	public void addOnHand(int quantity) {
		requirePositive(quantity);
		this.onHand += quantity;
	}

	public void removeOnHand(int quantity) {
		requirePositive(quantity);
		if (onHand - quantity < reserved + onLoan) {
			throw new InsufficientStockException("Only " + available() + " unit(s) of this item are free to remove");
		}
		this.onHand -= quantity;
	}

	public void reserve(int quantity) {
		requirePositive(quantity);
		if (available() < quantity) {
			throw new InsufficientStockException("Only " + available() + " unit(s) available, requested " + quantity);
		}
		this.reserved += quantity;
	}

	public void releaseReserved(int quantity) {
		requirePositive(quantity);
		if (reserved < quantity) {
			throw new IllegalStateException("Cannot release " + quantity + " reserved unit(s); only " + reserved + " reserved");
		}
		this.reserved -= quantity;
	}

	public void checkoutFromReservation(int quantity) {
		requirePositive(quantity);
		if (reserved < quantity) {
			throw new IllegalStateException("Cannot check out " + quantity + " reserved unit(s); only " + reserved + " reserved");
		}
		this.reserved -= quantity;
		this.onLoan += quantity;
	}

	public void checkoutDirect(int quantity) {
		requirePositive(quantity);
		if (available() < quantity) {
			throw new InsufficientStockException("Only " + available() + " unit(s) available, requested " + quantity);
		}
		this.onLoan += quantity;
	}

	public void checkin(int quantity) {
		requirePositive(quantity);
		if (onLoan < quantity) {
			throw new IllegalStateException("Cannot check in " + quantity + " unit(s); only " + onLoan + " on loan");
		}
		this.onLoan -= quantity;
	}

	private static void requirePositive(int quantity) {
		if (quantity <= 0) {
			throw new IllegalArgumentException("Quantity must be positive");
		}
	}

	public Long getId() {
		return id;
	}

	public Item getItem() {
		return item;
	}

	public Location getLocation() {
		return location;
	}

	public int getOnHand() {
		return onHand;
	}

	public int getReserved() {
		return reserved;
	}

	public int getOnLoan() {
		return onLoan;
	}

	public long getVersion() {
		return version;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

}
