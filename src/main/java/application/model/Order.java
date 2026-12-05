package application.model;

import java.time.LocalDateTime;

public class Order {
	private int id;
	private String customerName;
	private int tableNumber;
	private OrderStatus status;
	private LocalDateTime createdAt;

	public Order() {}

	public Order(int id, String customerName, int tableNumber, OrderStatus status, LocalDateTime createdAt) {
		this.id = id;
		this.customerName = customerName;
		this.tableNumber = tableNumber;
		this.status = status;
		this.createdAt = createdAt;
	}

	public int getId() {
		return id;
	}

	public String getCustomerName() {
		return customerName;
	}

	public int getTableNumber() {
		return tableNumber;
	}

	public OrderStatus getStatus() {
		return status;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setId(int id) {
		this.id = id;
	}

	public void setCustomerName(String customerName) {
		this.customerName = customerName;
	}

	public void setTableNumber(int tableNumber) {
		this.tableNumber = tableNumber;
	}

	public void setStatus(OrderStatus status) {
		this.status = status;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}
}