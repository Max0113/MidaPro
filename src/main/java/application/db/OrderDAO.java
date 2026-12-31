package application.db;

import application.model.MenuItem;
import application.model.Order;
import application.model.OrderItem;
import application.model.OrderStatus;
import application.model.PaymentDetails;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class OrderDAO {

    // -------------------------------------------------
    // READ: all menu items (Client app)
    // -------------------------------------------------
    public static List<MenuItem> getAllMenuItems() {
        List<MenuItem> list = new ArrayList<>();
        String sql = "SELECT id, name, price, category, description, is_available, image_path " +
                     "FROM menu_items WHERE is_available = TRUE ORDER BY category, name";

        try (Connection c = DBConnection.getConnection();
             Statement s = c.createStatement();
             ResultSet rs = s.executeQuery(sql)) {

            while (rs.next()) {
                list.add(new MenuItem(
                    rs.getInt("id"),
                    rs.getString("name"),
                    rs.getDouble("price"),
                    rs.getString("category"),
                    rs.getString("description"),
                    rs.getBoolean("is_available"),
                    rs.getString("image_path")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    // -------------------------------------------------
    // WRITE: insert order + items atomically (Client app)
    // -------------------------------------------------
    public static int placeOrder(String customerName, int tableNumber,
                                 List<OrderItem> items) {
        String sqlOrder = "INSERT INTO orders (customer_name, table_number, status) " +
                          "VALUES (?, ?, 'NEW')";
        String sqlItem  = "INSERT INTO order_items (order_id, menu_item_id, quantity) " +
                          "VALUES (?, ?, ?)";

        try (Connection c = DBConnection.getConnection()) {
            c.setAutoCommit(false);

            int orderId;
            try (PreparedStatement ps = c.prepareStatement(
                    sqlOrder, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, customerName);
                ps.setInt(2, tableNumber);
                ps.executeUpdate();

                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) {
                        c.rollback();
                        return -1;
                    }
                    orderId = keys.getInt(1);
                }
            }

            try (PreparedStatement ps = c.prepareStatement(sqlItem)) {
                for (OrderItem it : items) {
                    ps.setInt(1, orderId);
                    ps.setInt(2, it.getMenuItem().getId());
                    ps.setInt(3, it.getQuantity());
                    ps.addBatch();
                }
                ps.executeBatch();
            }

            c.commit();
            return orderId;

        } catch (SQLException e) {
            e.printStackTrace();
            return -1;
        }
    }

    // -------------------------------------------------
    // READ: paid orders by kitchen status (helper)
    // -------------------------------------------------
    public static List<Order> getOrdersByStatus(OrderStatus status) {
        List<Order> list = new ArrayList<>();
        String sql = "SELECT id, customer_name, table_number, status, created_at " +
                     "FROM orders WHERE is_paid = TRUE AND status = ? ORDER BY created_at ASC";

        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            String dbStatus;
            if (status == OrderStatus.READY) {
                dbStatus = "DONE";
            } else if (status == OrderStatus.PAID) {
                dbStatus = "NEW";
            } else {
                dbStatus = status.name();
            }
            ps.setString(1, dbStatus);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    OrderStatus mapped = OrderStatus.fromDatabase(rs.getString("status"), true);
                    list.add(new Order(
                        rs.getInt("id"),
                        rs.getString("customer_name"),
                        rs.getInt("table_number"),
                        mapped != null ? mapped : status,
                        rs.getTimestamp("created_at").toLocalDateTime()
                    ));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    // -------------------------------------------------
    // READ: paid orders with their items (Chef Active Orders screen)
    // Two simple queries: one for paid orders, one for all order lines.
    // The lines are then attached to their order in memory.
    // -------------------------------------------------
    public static List<Order> getAllOrdersWithItems() {
        String orderSql =
                "SELECT id, customer_name, table_number, status, created_at, " +
                "       is_paid, payment_method, discount_percent, tip_percent " +
                "FROM orders WHERE is_paid = TRUE ORDER BY created_at DESC";

        String itemSql =
                "SELECT oi.id, oi.order_id, oi.quantity, " +
                "       mi.id AS mid, mi.name, mi.price, mi.category, mi.description, " +
                "       mi.is_available, mi.image_path " +
                "FROM order_items oi " +
                "JOIN menu_items mi ON mi.id = oi.menu_item_id " +
                "ORDER BY oi.id";

        List<Order> orders = new ArrayList<>();
        Map<Integer, Order> ordersById = new HashMap<>();

        try (Connection c = DBConnection.getConnection()) {

            try (PreparedStatement ps = c.prepareStatement(orderSql);
                 ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    Timestamp created = rs.getTimestamp("created_at");
                    LocalDateTime createdAt = created != null
                            ? created.toLocalDateTime()
                            : LocalDateTime.now();

                    OrderStatus status = OrderStatus.fromDatabase(
                            rs.getString("status"),
                            rs.getBoolean("is_paid")
                    );
                    if (status == null) continue; // only paid orders are shown to the chef

                    Order order = new Order(
                            rs.getInt("id"),
                            rs.getString("customer_name"),
                            rs.getInt("table_number"),
                            status,
                            createdAt,
                            rs.getString("payment_method"),
                            rs.getDouble("discount_percent"),
                            rs.getDouble("tip_percent")
                    );

                    orders.add(order);
                    ordersById.put(order.getId(), order);
                }
            }

            try (PreparedStatement ps = c.prepareStatement(itemSql);
                 ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    Order order = ordersById.get(rs.getInt("order_id"));
                    if (order == null) continue;

                    MenuItem menuItem = new MenuItem(
                            rs.getInt("mid"),
                            rs.getString("name"),
                            rs.getDouble("price"),
                            rs.getString("category"),
                            rs.getString("description"),
                            rs.getBoolean("is_available"),
                            rs.getString("image_path")
                    );

                    order.addItem(new OrderItem(
                            rs.getInt("id"),
                            rs.getInt("order_id"),
                            menuItem,
                            rs.getInt("quantity")
                    ));
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return orders;
    }

    // -------------------------------------------------
    // READ: items of one order (Chef app details panel)
    // -------------------------------------------------
    public static List<OrderItem> getItemsForOrder(int orderId) {
        List<OrderItem> list = new ArrayList<>();
        String sql =
            "SELECT oi.id, oi.order_id, oi.quantity, " +
            "       mi.id AS mid, mi.name, mi.price, mi.category, mi.description, " +
            "       mi.is_available, mi.image_path " +
            "FROM order_items oi " +
            "JOIN menu_items mi ON mi.id = oi.menu_item_id " +
            "WHERE oi.order_id = ?";

        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setInt(1, orderId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    MenuItem m = new MenuItem(
                        rs.getInt("mid"),
                        rs.getString("name"),
                        rs.getDouble("price"),
                        rs.getString("category"),
                        rs.getString("description"),
                        rs.getBoolean("is_available"),
                        rs.getString("image_path")
                    );
                    list.add(new OrderItem(
                        rs.getInt("id"),
                        rs.getInt("order_id"),
                        m,
                        rs.getInt("quantity")
                    ));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    // -------------------------------------------------
    // WRITE: chef changes order status
    // -------------------------------------------------
    public static boolean updateStatus(int orderId, OrderStatus newStatus) {
        String sql = "UPDATE orders SET status = ? WHERE id = ?";

        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            // Translate the chef status back to the values allowed by the SQL column.
            String dbStatus;
            if (newStatus == OrderStatus.READY) {
                dbStatus = "DONE";
            } else if (newStatus == OrderStatus.PAID) {
                dbStatus = "NEW";
            } else {
                dbStatus = newStatus.name();
            }
            ps.setString(1, dbStatus);
            ps.setInt(2, orderId);
            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    // -------------------------------------------------
    // WRITE: cancel/delete an order (e.g. Back to Terminal on checkout)
    // order_items rows are removed automatically by ON DELETE CASCADE.
    // -------------------------------------------------
    public static boolean deleteOrder(int orderId) {
        String sql = "DELETE FROM orders WHERE id = ?";

        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setInt(1, orderId);
            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    // -------------------------------------------------
    // WRITE: save payment details and mark the order paid
    // -------------------------------------------------
    public static boolean markOrderPaid(int orderId, PaymentDetails payment) {
        String sql =
            "UPDATE orders SET is_paid = TRUE, payment_method = ?, discount_percent = ?, " +
            "tip_percent = ?, split_bill = ?, cash_tendered = ? WHERE id = ?";

        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setString(1, payment.paymentMethod());
            ps.setDouble(2, payment.discountPercent());
            ps.setDouble(3, payment.tipPercent());
            ps.setInt(4, payment.splitBill());
            ps.setDouble(5, payment.cashTendered());
            ps.setInt(6, orderId);

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
}