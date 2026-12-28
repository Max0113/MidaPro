package application.controller;

import application.db.OrderDAO;
import application.model.Order;
import application.model.OrderItem;
import application.model.OrderStatus;
import application.util.ThemeManager;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.javafx.FontIcon;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * Controller for the chef "Active Orders" page (opened with PIN 4321).
 *
 * It loads every order from the database, shows one card per order and lets
 * the chef filter the list by status, order type and table.
 * Sidebar buttons are UI-only for now.
 */
public class ChefOrdersController {

    private static final double CARD_WIDTH = 300;

    private final List<Order> allOrders = new ArrayList<>();
    private OrderStatus selectedStatus = null; // null = All

    @FXML private BorderPane root;
    @FXML private Button themeToggleButton;
    @FXML private FontIcon themeToggleIcon;

    @FXML private Label subtitleLabel;
    @FXML private ComboBox<String> typeFilter;
    @FXML private ComboBox<String> tableFilter;
    @FXML private HBox statusChipsBox;
    @FXML private FlowPane ordersGrid;
    @FXML private Label emptyLabel;

    // =========================
    // INITIALIZE
    // =========================

    @FXML
    public void initialize() {
        loadOrders();
        createFilters();
        createStatusChips();
        refreshOrders();
        updateThemeIcon();
    }

    private void loadOrders() {
        allOrders.clear();
        allOrders.addAll(OrderDAO.getAllOrdersWithItems());
        subtitleLabel.setText(allOrders.size() + " open and recent orders across dining & takeaway");
    }

    private void createFilters() {
        typeFilter.getItems().addAll("All Types", "Dine In", "Takeaway", "Delivery");
        typeFilter.setValue("All Types");
        typeFilter.valueProperty().addListener((obs, oldValue, newValue) -> refreshOrders());

        tableFilter.getItems().add("All Tables");
        TreeSet<String> locations = new TreeSet<>();
        for (Order order : allOrders) {
            locations.add(order.getLocationLabel());
        }
        tableFilter.getItems().addAll(locations);
        tableFilter.setValue("All Tables");
        tableFilter.valueProperty().addListener((obs, oldValue, newValue) -> refreshOrders());
    }

    private void createStatusChips() {
        statusChipsBox.getChildren().clear();

        addStatusChip("All (" + allOrders.size() + ")", null, true);

        for (OrderStatus status : OrderStatus.values()) {
            addStatusChip(status.getLabel(), status, false);
        }
    }

    private void addStatusChip(String text, OrderStatus status, boolean selected) {
        Button chip = new Button(text);
        chip.getStyleClass().add("status-chip");
        chip.setFocusTraversable(false);
        if (selected) {
            chip.getStyleClass().add("selected");
        }

        chip.setOnAction(e -> {
            selectedStatus = status;
            for (var node : statusChipsBox.getChildren()) {
                node.getStyleClass().remove("selected");
            }
            chip.getStyleClass().add("selected");
            refreshOrders();
        });

        statusChipsBox.getChildren().add(chip);
    }

    // =========================
    // DARK / LIGHT MODE
    // =========================

    @FXML
    private void toggleTheme() {
        ThemeManager.toggle(root);
        updateThemeIcon();
    }

    private void updateThemeIcon() {
        themeToggleIcon.setIconLiteral(ThemeManager.isDark() ? "fth-sun" : "fth-moon");
    }

    // =========================
    // ORDERS GRID
    // =========================

    private void refreshOrders() {
        ordersGrid.getChildren().clear();

        String selectedType = typeFilter.getValue();
        String selectedTable = tableFilter.getValue();

        int shown = 0;
        for (Order order : allOrders) {
            if (selectedStatus != null && order.getStatus() != selectedStatus) {
                continue;
            }
            if (selectedType != null && !selectedType.equals("All Types")
                    && !order.getOrderTypeLabel().equals(selectedType)) {
                continue;
            }
            if (selectedTable != null && !selectedTable.equals("All Tables")
                    && !order.getLocationLabel().equals(selectedTable)) {
                continue;
            }

            ordersGrid.getChildren().add(createOrderCard(order));
            shown++;
        }

        boolean empty = shown == 0;
        emptyLabel.setVisible(empty);
        emptyLabel.setManaged(empty);
    }

    private VBox createOrderCard(Order order) {
        VBox card = new VBox(8);
        card.getStyleClass().add("order-card");
        card.setPrefWidth(CARD_WIDTH);
        card.setPadding(new Insets(16));

        // --- header: #id  location chip  ...  status badge ---
        Label orderId = new Label("#" + order.getId());
        orderId.getStyleClass().add("order-id");

        Label location = new Label(order.getLocationLabel());
        location.getStyleClass().add("location-chip");

        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);

        Label status = new Label(order.getStatus().getLabel());
        status.getStyleClass().addAll("status-badge", statusStyleClass(order.getStatus()));

        HBox header = new HBox(8, orderId, location, headerSpacer, status);
        header.setAlignment(Pos.CENTER_LEFT);

        // --- subtitle: type • age • customer ---
        Label subtitle = new Label(
                order.getOrderTypeLabel() + " • " + order.getAgeText() + " • " + order.getCustomerDisplay()
        );
        subtitle.getStyleClass().add("order-sub");

        // --- items ---
        VBox itemsBox = new VBox(5);
        if (order.getItems().isEmpty()) {
            Label none = new Label("No items");
            none.getStyleClass().add("order-item-name");
            itemsBox.getChildren().add(none);
        } else {
            for (OrderItem item : order.getItems()) {
                Label itemName = new Label(item.getQuantity() + "× " + item.getMenuItem().getName());
                itemName.getStyleClass().add("order-item-name");

                Region spacer = new Region();
                HBox.setHgrow(spacer, Priority.ALWAYS);

                Label lineTotal = new Label(String.format("$%.2f", item.getSubtotal()));
                lineTotal.getStyleClass().add("order-item-price");

                HBox row = new HBox(itemName, spacer, lineTotal);
                row.setAlignment(Pos.CENTER_LEFT);
                itemsBox.getChildren().add(row);
            }
        }

        Separator separator = new Separator();
        separator.getStyleClass().add("card-separator");

        // --- footer: total + action buttons ---
        Label total = new Label(String.format("$%.2f", order.getTotal()));
        total.getStyleClass().add("order-total");

        Region footerSpacer = new Region();
        HBox.setHgrow(footerSpacer, Priority.ALWAYS);

        HBox actions = createActions(order.getStatus());

        HBox footer = new HBox(8, total, footerSpacer, actions);
        footer.setAlignment(Pos.CENTER_LEFT);

        card.getChildren().addAll(header, subtitle, itemsBox, separator, footer);
        return card;
    }

    private HBox createActions(OrderStatus status) {
        HBox actions = new HBox(6);
        actions.setAlignment(Pos.CENTER_RIGHT);

        switch (status) {
            case NEW, PREPARING -> {
                actions.getChildren().addAll(
                        createActionButton("Edit", "secondary-small"),
                        createActionButton("Cancel", "danger-small")
                );
            }
            case READY -> {
                actions.getChildren().addAll(
                        createActionButton("Pay", "primary-small"),
                        createActionButton("Cancel", "danger-small")
                );
            }
            case SERVED -> actions.getChildren().add(
                    createActionButton("Checkout", "primary-small")
            );
            case PAID -> {
                Label closed = new Label("Closed");
                closed.getStyleClass().add("closed-label");
                actions.getChildren().add(closed);
            }
        }

        return actions;
    }

    private Button createActionButton(String text, String styleClass) {
        Button button = new Button(text);
        button.getStyleClass().addAll("card-button", styleClass);
        button.setFocusTraversable(false);
        button.setOnAction(e -> showAlert(
                Alert.AlertType.INFORMATION,
                text + " Order",
                "This action is not connected yet in this first version."
        ));
        return button;
    }

    private static String statusStyleClass(OrderStatus status) {
        return "status-" + status.name().toLowerCase();
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
