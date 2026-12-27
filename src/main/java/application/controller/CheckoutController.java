package application.controller;

import application.db.OrderDAO;
import application.model.OrderItem;
import application.model.PaymentDetails;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.javafx.FontIcon;

import java.util.ArrayList;
import java.util.List;

/**
 * Controller for the "Payment & Checkout" screen.
 *
 * It receives the order from MainController, lets the cashier choose
 * discount / split bill / tip / payment method, calculates the totals,
 * and finally saves the payment to the database.
 */
public class CheckoutController {

    private static final double TAX_RATE = 0.10;

    // =========================
    // ORDER DATA (given by MainController)
    // =========================

    private int orderId;
    private String customerName;
    private String tableLabel;
    private String orderType;
    private final List<OrderItem> items = new ArrayList<>();
    private boolean orderReady = false;

    // =========================
    // CHECKOUT STATE
    // =========================

    private double subtotal = 0;
    private double totalDue = 0;
    private double discountPercent = 0;
    private double tipPercent = 0;
    private int splitBill = 1;
    private String paymentMethod = "Cash";
    private double cashTendered = 0;

    private Runnable onBack;
    private Runnable onPaid;

    // =========================
    // FXML COMPONENTS
    // =========================

    @FXML private Label subtitleLabel;
    @FXML private Label statusBadgeLabel;

    @FXML private Label itemCountLabel;
    @FXML private VBox summaryItemsBox;
    @FXML private TextField discountField;
    @FXML private Button splitMinusButton;
    @FXML private Button splitPlusButton;
    @FXML private Label splitBillLabel;
    @FXML private HBox tipBox;
    @FXML private Label subtotalLabel;
    @FXML private Label discountAmountLabel;
    @FXML private Label taxLabel;
    @FXML private Label tipAmountLabel;
    @FXML private Label totalDueLabel;

    @FXML private HBox paymentMethodBox;
    @FXML private TextField cashTenderedField;
    @FXML private Label changeDueLabel;
    @FXML private HBox quickAmountsBox;
    @FXML private TextField emailField;

    // =========================
    // INITIALIZE
    // =========================

    @FXML
    public void initialize() {
        discountField.setText("0");

        // When the discount changes, recalculate the totals.
        discountField.textProperty().addListener((obs, oldValue, newValue) -> {
            if (!orderReady) return;
            discountPercent = clamp(parseDouble(newValue), 0, 100);
            recalculate();
        });

        // When the cash amount changes, update the change due.
        cashTenderedField.textProperty().addListener((obs, oldValue, newValue) -> {
            if (!orderReady) return;
            cashTendered = Math.max(0, parseDouble(newValue));
            updateChangeDue();
        });

        createTipButtons();
        createPaymentMethodButtons();
    }

    /** Called by MainController after the FXML is loaded. */
    public void setOrder(int orderId, String customerName, String tableLabel,
                         String orderType, List<OrderItem> items) {
        this.orderId = orderId;
        this.customerName = customerName;
        this.tableLabel = tableLabel;
        this.orderType = orderType;
        this.items.clear();
        this.items.addAll(items);

        subtitleLabel.setText("Order #" + orderId + " • " + tableLabel + " • " + orderType);

        // Reset checkout values each time the screen is opened.
        discountPercent = 0;
        tipPercent = 0;
        splitBill = 1;
        cashTendered = 0;
        discountField.setText("0");
        splitBillLabel.setText("1");
        cashTenderedField.setText("0.00");

        populateSummaryItems();
        orderReady = true;

        selectPaymentMethod("Cash");
    }

    public void setOnBack(Runnable onBack) {
        this.onBack = onBack;
    }

    public void setOnPaid(Runnable onPaid) {
        this.onPaid = onPaid;
    }

    // =========================
    // ORDER SUMMARY
    // =========================

    private void populateSummaryItems() {
        summaryItemsBox.getChildren().clear();

        int itemCount = 0;
        subtotal = 0;

        for (OrderItem item : items) {
            int quantity = item.getQuantity();
            double unitPrice = item.getMenuItem().getPrice();
            double lineTotal = item.getSubtotal();

            itemCount += quantity;
            subtotal += lineTotal;

            Label name = new Label(item.getMenuItem().getName());
            name.getStyleClass().add("checkout-item-name");

            Label detail = new Label(String.format("%d × $%.2f", quantity, unitPrice));
            detail.getStyleClass().add("checkout-item-sub");

            VBox left = new VBox(2, name, detail);
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);

            Label lineTotalLabel = new Label(String.format("$%.2f", lineTotal));
            lineTotalLabel.getStyleClass().add("checkout-item-total");

            HBox row = new HBox(left, spacer, lineTotalLabel);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("checkout-item-row");

            summaryItemsBox.getChildren().add(row);
        }

        itemCountLabel.setText(itemCount + (itemCount == 1 ? " item" : " items"));
    }

    // =========================
    // TIP CHIPS
    // =========================

    private void createTipButtons() {
        tipBox.getChildren().clear();

        int[] tips = {0, 10, 15, 20};
        for (int value : tips) {
            Button button = new Button(value + "%");
            button.getStyleClass().add("tip-chip");
            button.setFocusTraversable(false);
            button.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(button, Priority.ALWAYS);

            if (value == 0) {
                button.getStyleClass().add("active");
            }

            button.setOnAction(e -> {
                tipPercent = value;
                for (var node : tipBox.getChildren()) {
                    node.getStyleClass().remove("active");
                }
                button.getStyleClass().add("active");
                recalculate();
            });

            tipBox.getChildren().add(button);
        }
    }

    // =========================
    // SPLIT BILL
    // =========================

    @FXML
    private void decreaseSplit() {
        if (splitBill > 1) {
            splitBill--;
            splitBillLabel.setText(String.valueOf(splitBill));
        }
    }

    @FXML
    private void increaseSplit() {
        splitBill++;
        splitBillLabel.setText(String.valueOf(splitBill));
    }

    // =========================
    // PAYMENT METHOD BUTTONS
    // =========================

    private void createPaymentMethodButtons() {
        paymentMethodBox.getChildren().clear();

        String[] methods = {"Cash", "Card", "Cash + Card"};
        String[] icons = {"fth-dollar-sign", "fth-credit-card", "fth-git-branch"};

        for (int i = 0; i < methods.length; i++) {
            String method = methods[i];
            Button button = new Button(method, new FontIcon(icons[i]));
            button.getStyleClass().add("pay-method");
            button.setFocusTraversable(false);
            button.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(button, Priority.ALWAYS);

            button.setOnAction(e -> selectPaymentMethod(method));
            paymentMethodBox.getChildren().add(button);
        }
    }

    private void selectPaymentMethod(String method) {
        paymentMethod = method;

        // Highlight the chosen button.
        for (var node : paymentMethodBox.getChildren()) {
            node.getStyleClass().remove("active");
            if (node instanceof Button button && button.getText().equals(method)) {
                button.getStyleClass().add("active");
            }
        }

        boolean isCardOnly = method.equals("Card");
        cashTenderedField.setDisable(isCardOnly);

        for (var node : quickAmountsBox.getChildren()) {
            node.setDisable(isCardOnly);
        }

        if (orderReady) {
            if (isCardOnly) {
                cashTendered = totalDue;
                cashTenderedField.setText(String.format("%.2f", totalDue));
            } else if (paymentMethod.equals("Cash")) {
                cashTendered = parseDouble(cashTenderedField.getText());
            }
            recalculate();
        }
    }

    // =========================
    // CASH TENDERED + QUICK AMOUNTS
    // =========================

    private void createQuickAmountButtons() {
        quickAmountsBox.getChildren().clear();

        // "Exact" pays the total due.
        Button exactButton = new Button("Exact");
        exactButton.getStyleClass().add("quick-amount");
        exactButton.setFocusTraversable(false);
        exactButton.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(exactButton, Priority.ALWAYS);
        exactButton.setOnAction(e -> setCashTendered(totalDue));
        quickAmountsBox.getChildren().add(exactButton);

        // Next round amounts: for $26.95 -> $30, $40, $50 (same idea as the design).
        double firstRound = Math.ceil(totalDue / 10.0) * 10.0;
        if (firstRound == totalDue) {
            firstRound += 10;
        }

        for (int i = 0; i < 3; i++) {
            double amount = firstRound + i * 10;
            Button button = new Button(String.format("$%.0f", amount));
            button.getStyleClass().add("quick-amount");
            button.setFocusTraversable(false);
            button.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(button, Priority.ALWAYS);
            button.setOnAction(e -> setCashTendered(amount));
            quickAmountsBox.getChildren().add(button);
        }
    }

    private void setCashTendered(double amount) {
        cashTendered = amount;
        cashTenderedField.setText(String.format("%.2f", amount));
        updateChangeDue();
    }

    private void updateChangeDue() {
        double change = 0;
        if (paymentMethod.equals("Cash")) {
            change = Math.max(0, cashTendered - totalDue);
        }
        changeDueLabel.setText(String.format("$%.2f", change));
    }

    // =========================
    // TOTALS
    // =========================

    private void recalculate() {
        double discountAmount = subtotal * discountPercent / 100.0;
        double taxableAmount = subtotal - discountAmount;
        double tax = taxableAmount * TAX_RATE;
        double tipAmount = subtotal * tipPercent / 100.0;
        totalDue = taxableAmount + tax + tipAmount;

        subtotalLabel.setText(String.format("$%.2f", subtotal));
        discountAmountLabel.setText(String.format("-$%.2f", discountAmount));
        taxLabel.setText(String.format("$%.2f", tax));
        tipAmountLabel.setText(String.format("$%.2f", tipAmount));
        totalDueLabel.setText(String.format("$%.2f", totalDue));

        if (paymentMethod.equals("Card")) {
            cashTendered = totalDue;
            cashTenderedField.setText(String.format("%.2f", totalDue));
        }

        createQuickAmountButtons();
        updateChangeDue();
    }

    // =========================
    // RECEIPT DELIVERY (demo actions)
    // =========================

    @FXML
    private void handlePrintReceipt() {
        showAlert(Alert.AlertType.INFORMATION, "Print Receipt",
                "Receipt for order #" + orderId + " would be printed now.");
    }

    @FXML
    private void handleSendEmail() {
        String email = emailField.getText() == null ? "" : emailField.getText().trim();
        if (!email.contains("@")) {
            showAlert(Alert.AlertType.WARNING, "Invalid Email", "Please enter a valid email address.");
            return;
        }
        showAlert(Alert.AlertType.INFORMATION, "Receipt Sent",
                "Receipt for order #" + orderId + " sent to " + email + " (demo).");
    }

    // =========================
    // BACK / PAY BUTTONS
    // =========================

    @FXML
    private void handleBack() {
        if (onBack != null) {
            onBack.run();
        }
    }

    @FXML
    private void handleMarkPaid() {
        // --- validate cash amount ---
        if (paymentMethod.equals("Cash") && cashTendered + 0.001 < totalDue) {
            showAlert(Alert.AlertType.WARNING, "Insufficient Cash",
                    "Cash tendered must be at least the total due.");
            return;
        }
        if (paymentMethod.equals("Cash + Card")
                && (cashTendered < 0 || cashTendered > totalDue + 0.001)) {
            showAlert(Alert.AlertType.WARNING, "Invalid Cash Amount",
                    "For Cash + Card, the cash amount must be between 0 and the total due.");
            return;
        }

        double recordedCash = paymentMethod.equals("Card") ? totalDue : cashTendered;
        PaymentDetails payment = new PaymentDetails(
                paymentMethod, discountPercent, splitBill, tipPercent, recordedCash
        );

        boolean saved = OrderDAO.markOrderPaid(orderId, payment);
        if (!saved) {
            showAlert(Alert.AlertType.ERROR, "Database Error", "Could not save the payment. Check console.");
            return;
        }

        statusBadgeLabel.setText("Status: Paid");
        showAlert(Alert.AlertType.INFORMATION, "Order Paid",
                "Order #" + orderId + " for " + customerName + " has been paid.\n" +
                "Total paid: " + totalDueLabel.getText());

        if (onPaid != null) {
            onPaid.run();
        }
    }

    // =========================
    // SMALL HELPERS
    // =========================

    private static double parseDouble(String text) {
        try {
            return Double.parseDouble(text.trim());
        } catch (Exception e) {
            return 0;
        }
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
