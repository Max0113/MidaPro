package application.model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * One order row from the database.
 *
 * The order fields (status, time, customer, table) were already used by the
 * cashier side. Payment fields (method, discount, tip) and the item list were
 * added so the chef "Active Orders" screen can show the same orders.
 */
public class Order {

    private static final double TAX_RATE = 0.10;

    private int id;
    private String customerName;
    private int tableNumber;
    private OrderStatus status;
    private LocalDateTime createdAt;

    // Added for the chef Active Orders screen / checkout totals
    private String paymentMethod;
    private double discountPercent;
    private double tipPercent;
    private final List<OrderItem> items = new ArrayList<>();

    public Order() {}

    /** Original constructor, kept so existing code still compiles. */
    public Order(int id, String customerName, int tableNumber, OrderStatus status, LocalDateTime createdAt) {
        this.id = id;
        this.customerName = customerName;
        this.tableNumber = tableNumber;
        this.status = status;
        this.createdAt = createdAt;
    }

    /** Constructor with payment fields used when loading orders for the chef screen. */
    public Order(int id, String customerName, int tableNumber, OrderStatus status,
                 LocalDateTime createdAt, String paymentMethod,
                 double discountPercent, double tipPercent) {
        this(id, customerName, tableNumber, status, createdAt);
        this.paymentMethod = paymentMethod;
        this.discountPercent = discountPercent;
        this.tipPercent = tipPercent;
    }

    public void addItem(OrderItem item) {
        items.add(item);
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

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public double getDiscountPercent() {
        return discountPercent;
    }

    public double getTipPercent() {
        return tipPercent;
    }

    public List<OrderItem> getItems() {
        return items;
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

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public void setDiscountPercent(double discountPercent) {
        this.discountPercent = discountPercent;
    }

    public void setTipPercent(double tipPercent) {
        this.tipPercent = tipPercent;
    }

    // -------------------------------------------------
    // Helpers used by the chef orders screen
    // -------------------------------------------------

    /** "Table 01" or "Counter" when there is no table number. */
    public String getLocationLabel() {
        return tableNumber > 0 ? String.format("Table %02d", tableNumber) : "Counter";
    }

    /** Simple order type shown in the card subtitle. */
    public String getOrderTypeLabel() {
        return tableNumber > 0 ? "Dine In" : "Takeaway";
    }

    public String getCustomerDisplay() {
        return customerName == null || customerName.isBlank() ? "Guest" : customerName;
    }

    /** Short relative time such as "2m ago" or "1h ago". */
    public String getAgeText() {
        if (createdAt == null) {
            return "just now";
        }
        Duration age = Duration.between(createdAt, LocalDateTime.now());
        long minutes = Math.max(0, age.toMinutes());
        if (minutes < 1) {
            return "just now";
        }
        if (minutes < 60) {
            return minutes + "m ago";
        }
        long hours = minutes / 60;
        if (hours < 24) {
            return hours + "h ago";
        }
        return (hours / 24) + "d ago";
    }

    public double getSubtotal() {
        double subtotal = 0;
        for (OrderItem item : items) {
            subtotal += item.getSubtotal();
        }
        return subtotal;
    }

    /** Same calculation as the checkout screen: discount, then 10% tax, plus tip. */
    public double getTotal() {
        double subtotal = getSubtotal();
        double discountAmount = subtotal * discountPercent / 100.0;
        double taxable = subtotal - discountAmount;
        double tax = taxable * TAX_RATE;
        double tip = subtotal * tipPercent / 100.0;
        return taxable + tax + tip;
    }
}
