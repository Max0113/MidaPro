package application.controller;

import application.db.OrderDAO;
import application.model.Order;
import application.model.OrderItem;
import application.model.OrderStatus;
import application.util.ThemeManager;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.kordamp.ikonli.javafx.FontIcon;

import java.time.LocalDateTime;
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

    /** How often the chef screen re-reads orders from MySQL (in seconds). */
    private static final double POLL_INTERVAL_SECONDS = 2;

    private final List<Order> allOrders = new ArrayList<>();
    private OrderStatus selectedStatus = null; // null = All

    private Timeline pollTimeline;
    private String lastOrdersSignature = "";
    private boolean updatingFilters = false;

    @FXML private BorderPane root;
    @FXML private Button themeToggleButton;
    @FXML private FontIcon themeToggleIcon;

    @FXML private Label subtitleLabel;
    @FXML private ComboBox<String> typeFilter;
    @FXML private ComboBox<String> tableFilter;
    @FXML private HBox statusChipsBox;
    @FXML private ScrollPane ordersScroll;
    @FXML private FlowPane ordersGrid;
    @FXML private Label emptyLabel;

    // =========================
    // INITIALIZE
    // =========================

    @FXML
    public void initialize() {
        loadOrders();
        setupFilters();
        createStatusChips();
        refreshOrders();
        lastOrdersSignature = buildOrdersSignature();
        startPolling();
        updateThemeIcon();
    }

    private void loadOrders() {
        allOrders.clear();
        allOrders.addAll(OrderDAO.getAllOrdersWithItems());
        subtitleLabel.setText(allOrders.size() + " open and recent orders across dining & takeaway");
    }

    private void setupFilters() {
        typeFilter.getItems().addAll("All Types", "Dine In", "Takeaway", "Delivery");
        typeFilter.setValue("All Types");
        typeFilter.valueProperty().addListener((obs, oldValue, newValue) -> {
            if (!updatingFilters) {
                refreshOrders();
            }
        });

        tableFilter.getItems().add("All Tables");
        tableFilter.setValue("All Tables");
        refreshTableFilterOptions();
        tableFilter.valueProperty().addListener((obs, oldValue, newValue) -> {
            if (!updatingFilters) {
                refreshOrders();
            }
        });
    }

    /** Rebuilds the table dropdown while keeping the currently selected table if it still exists. */
    private void refreshTableFilterOptions() {
        String current = tableFilter.getValue();
        TreeSet<String> locations = new TreeSet<>();
        for (Order order : allOrders) {
            locations.add(order.getLocationLabel());
        }

        List<String> options = new ArrayList<>();
        options.add("All Tables");
        options.addAll(locations);

        updatingFilters = true;
        tableFilter.getItems().setAll(options);
        tableFilter.setValue(current != null && options.contains(current) ? current : "All Tables");
        updatingFilters = false;
    }

    private void createStatusChips() {
        statusChipsBox.getChildren().clear();

        addStatusChip("All (" + allOrders.size() + ")", null, selectedStatus == null);

        for (OrderStatus status : OrderStatus.values()) {
            addStatusChip(status.getLabel(), status, status == selectedStatus);
        }
    }

    // =========================
    // AUTO POLLING
    // =========================

    /**
     * Starts a JavaFX Timeline that runs pollOrders() every few seconds.
     * This is how a new order placed on the cashier screen automatically
     * appears on the chef screen without pressing any refresh button.
     */
    private void startPolling() {
        pollTimeline = new Timeline(new KeyFrame(
                Duration.seconds(POLL_INTERVAL_SECONDS),
                event -> pollOrders()
        ));
        pollTimeline.setCycleCount(Timeline.INDEFINITE);

        // Stop the timer if this screen is replaced, so it does not keep querying the DB.
        root.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null && pollTimeline != null) {
                pollTimeline.stop();
            }
        });

        pollTimeline.play();
    }

    private void pollOrders() {
        loadOrders();
        String newSignature = buildOrdersSignature();

        // Only rebuild the cards when order data changed (or once per minute for "2m ago" text).
        if (!newSignature.equals(lastOrdersSignature)) {
            lastOrdersSignature = newSignature;
            refreshTableFilterOptions();
            createStatusChips();
            refreshOrders();
        }
    }

    /**
     * Builds a small text fingerprint of all orders and their items.
     * If the fingerprint is unchanged, there is nothing new to draw.
     * The current minute is included so relative time labels ("2m ago") update.
     */
    private String buildOrdersSignature() {
        StringBuilder signature = new StringBuilder();
        signature.append("minute=").append(LocalDateTime.now().getMinute()).append('|');

        for (Order order : allOrders) {
            signature.append(order.getId()).append(':')
                    .append(order.getStatus()).append(':')
                    .append(order.getTableNumber()).append(':')
                    .append(order.getCustomerDisplay()).append(':');

            for (OrderItem item : order.getItems()) {
                signature.append(item.getMenuItem().getId()).append('x')
                        .append(item.getQuantity()).append(',');
            }
            signature.append(';');
        }
        return signature.toString();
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
        double scrollPosition = ordersScroll != null ? ordersScroll.getVvalue() : 0;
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

        if (ordersScroll != null && !empty) {
            Platform.runLater(() -> ordersScroll.setVvalue(scrollPosition));
        }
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

        // A New order becomes Prepared when the chef clicks its card.
        if (order.getStatus() == OrderStatus.NEW) {
            card.setCursor(Cursor.HAND);
            card.setOnMouseClicked(event -> {
                if (!isInsideButton(event.getTarget())) {
                    markOrderPrepared(order);
                }
            });
        }

        return card;
    }

    /** Called when the chef clicks a New order card: saves status PREPARING in MySQL. */
    private void markOrderPrepared(Order order) {
        if (!OrderDAO.updateStatus(order.getId(), OrderStatus.PREPARING)) {
            showAlert(Alert.AlertType.ERROR, "Update Failed",
                    "Could not update order #" + order.getId() + ". Check the database connection.");
            return;
        }

        // Reload immediately so the card shows the new "Prepared" badge without waiting for polling.
        loadOrders();
        lastOrdersSignature = buildOrdersSignature();
        refreshTableFilterOptions();
        createStatusChips();
        refreshOrders();
    }

    /** True when a mouse click happened on a button (so the card click should be ignored). */
    private static boolean isInsideButton(Object target) {
        if (!(target instanceof Node node)) {
            return false;
        }
        while (node != null) {
            if (node instanceof Button) {
                return true;
            }
            node = node.getParent();
        }
        return false;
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
