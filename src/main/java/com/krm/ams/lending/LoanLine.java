package com.krm.ams.lending;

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
import jakarta.persistence.Table;

/**
 * One item/location/quantity within a {@link Loan}. Supports partial returns.
 */
@Entity
@Table(name = "loan_lines")
public class LoanLine {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "loan_id", nullable = false)
	private Loan loan;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "item_id", nullable = false)
	private Item item;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "location_id", nullable = false)
	private Location location;

	@Column(nullable = false)
	private int quantity;

	@Column(name = "quantity_returned", nullable = false)
	private int quantityReturned;

	protected LoanLine() {
		// for JPA
	}

	public LoanLine(Loan loan, Item item, Location location, int quantity) {
		if (quantity <= 0) {
			throw new IllegalArgumentException("Quantity must be positive");
		}
		this.loan = loan;
		this.item = item;
		this.location = location;
		this.quantity = quantity;
	}

	public int getRemaining() {
		return quantity - quantityReturned;
	}

	public boolean isFullyReturned() {
		return quantityReturned == quantity;
	}

	void recordReturn(int quantityToReturn) {
		if (quantityToReturn <= 0) {
			throw new IllegalArgumentException("Return quantity must be positive");
		}
		if (quantityToReturn > getRemaining()) {
			throw new IllegalArgumentException(
					"Cannot return " + quantityToReturn + " unit(s); only " + getRemaining() + " outstanding");
		}
		this.quantityReturned += quantityToReturn;
	}

	public Long getId() {
		return id;
	}

	public Loan getLoan() {
		return loan;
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

	public int getQuantityReturned() {
		return quantityReturned;
	}

}
