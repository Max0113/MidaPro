package application.model;

public class OrderItem {
	private int id;
	private int orderId;
	private MenuItem menuItem;
	private int quantity;

	public OrderItem() {}

	public OrderItem(int id, int orderId, MenuItem menuItem, int quantity) {
		this.id = id;
		this.orderId = orderId;
		this.menuItem = menuItem;
		this.quantity = quantity;
	}

	public double getSubtotal() {
		return menuItem.getPrice() * quantity;
	}

	public int getId() {
		return id;
	}

	public int getOrderId() {
		return orderId;
	}

	public MenuItem getMenuItem() {
		return menuItem;
	}

	public int getQuantity() {
		return quantity;
	}

	public void setId(int id) {
		this.id = id;
	}

	public void setOrderId(int orderId) {
		this.orderId = orderId;
	}

	public void setMenuItem(MenuItem m) {
		this.menuItem = m;
	}

	public void setQuantity(int quantity) {
		this.quantity = quantity;
	}
}