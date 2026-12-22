package com.krm.ams.inventory;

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
import jakarta.persistence.Table;

/**
 * Immutable audit record of a manual stock change (new, broken or correction).
 */
@Entity
@Table(name = "stock_adjustments")
public class StockAdjustment {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "item_id", nullable = false)
	private Item item;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "location_id", nullable = false)
	private Location location;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private AdjustmentType type;

	@Column(name = "quantity_delta", nullable = false)
	private int quantityDelta;

	@Column(length = 500)
	private String reason;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "performed_by", nullable = false)
	private User performedBy;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	protected StockAdjustment() {
		// for JPA
	}

	public StockAdjustment(Item item, Location location, AdjustmentType type, int quantityDelta, String reason, User performedBy) {
		this.item = item;
		this.location = location;
		this.type = type;
		this.quantityDelta = quantityDelta;
		this.reason = reason;
		this.performedBy = performedBy;
	}

	@PrePersist
	void onCreate() {
		this.createdAt = Instant.now();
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

	public AdjustmentType getType() {
		return type;
	}

	public int getQuantityDelta() {
		return quantityDelta;
	}

	public String getReason() {
		return reason;
	}

	public User getPerformedBy() {
		return performedBy;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
