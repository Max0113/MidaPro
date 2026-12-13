package application.db;

import application.model.MenuItem;
import application.model.Order;
import application.model.OrderItem;
import application.model.OrderStatus;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class OrderDAO {

    // -------------------------------------------------
    // READ: all menu items (Client app)
    // -------------------------------------------------
    public static List<MenuItem> getAllMenuItems() {
        List<MenuItem> list = new ArrayList<>();
        String sql = "SELECT id, name, price, category, is_available, image_path " +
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
    // READ: orders by status (Chef app polling)
    // -------------------------------------------------
    public static List<Order> getOrdersByStatus(OrderStatus status) {
        List<Order> list = new ArrayList<>();
        String sql = "SELECT id, customer_name, table_number, status, created_at " +
                     "FROM orders WHERE status = ? ORDER BY created_at ASC";

        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setString(1, status.name());

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Order(
                        rs.getInt("id"),
                        rs.getString("customer_name"),
                        rs.getInt("table_number"),
                        OrderStatus.valueOf(rs.getString("status")),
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
    // READ: items of one order (Chef app details panel)
    // -------------------------------------------------
    public static List<OrderItem> getItemsForOrder(int orderId) {
        List<OrderItem> list = new ArrayList<>();
        String sql =
            "SELECT oi.id, oi.order_id, oi.quantity, " +
            "       mi.id AS mid, mi.name, mi.price, mi.category, " +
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

            ps.setString(1, newStatus.name());
            ps.setInt(2, orderId);
            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
}