package application.controller;

import application.db.OrderDAO;
import application.model.MenuItem;
import application.model.OrderItem;
import application.util.ThemeManager;
import application.util.Utils;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import org.kordamp.ikonli.javafx.FontIcon;

import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * Controller for the main POS screen (menu + cart).
 *
 * In short:
 *  - menu items are loaded from the database once at startup
 *  - the cart is kept in memory as "menuItemId -> quantity"
 *  - clicking "Proceed to Payment" saves the order and opens the checkout screen
 */
public class MainController {

    private static final double TAX_RATE = 0.10;
    private static final double CARD_WIDTH = 238;
    private static final double IMAGE_WIDTH = 214;
    private static final double IMAGE_HEIGHT = 130;

    // =========================
    // STATE
    // =========================

    /** cart: menuItemId -> quantity (LinkedHashMap keeps the order items were added) */
    private final Map<Integer, Integer> cart = new LinkedHashMap<>();

    /** menu loaded from the database in initialize() */
    private final List<MenuItem> menuItems = new ArrayList<>();

    /** fast lookup: id -> MenuItem */
    private final Map<Integer, MenuItem> menuById = new HashMap<>();

    private String selectedCategory = "All";
    private String selectedOrderType = "Dine In";

    // =========================
    // FXML COMPONENTS
    // =========================

    @FXML private BorderPane root;
    @FXML private Button themeToggleButton;
    @FXML private FontIcon themeToggleIcon;

    @FXML private Label availableCountLabel;
    @FXML private TextField searchField;
    @FXML private HBox categoriesBox;
    @FXML private FlowPane productGrid;

    @FXML private Label orderNumberLabel;
    @FXML private ComboBox<String> tableCombo;
    @FXML private TextField customerField;
    @FXML private HBox orderTypes;
    @FXML private VBox cartItems;
    @FXML private Label itemCountLabel;
    @FXML private Label subtotalLabel;
    @FXML private Label taxLabel;
    @FXML private Label totalLabel;
    @FXML private Button paymentButton;

    // =========================
    // INITIALIZE
    // =========================

    @FXML
    public void initialize() {
        tableCombo.getItems().addAll("Table 01", "Table 02", "Table 03", "Table 04");
        tableCombo.setValue("Table 01");

        loadMenuFromDb();
        availableCountLabel.setText(menuItems.size() + " items available");

        createCategoryButtons();
        createOrderTypeButtons();

        searchField.textProperty().addListener((obs, oldValue, newValue) -> refreshProducts(newValue));

        refreshProducts("");
        refreshCart();
        updateThemeIcon();
    }

    private void loadMenuFromDb() {
        menuItems.clear();
        menuById.clear();

        for (MenuItem item : OrderDAO.getAllMenuItems()) {
            menuItems.add(item);
            menuById.put(item.getId(), item);
        }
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
    // CATEGORY CHIPS
    // =========================

    private void createCategoryButtons() {
        // Build the category list from the database data (insertion order kept).
        LinkedHashSet<String> categories = new LinkedHashSet<>();
        categories.add("All");
        menuItems.forEach(item -> categories.add(item.getCategory()));

        for (String category : categories) {
            Button button = new Button(category);
            button.getStyleClass().add("category-button");
            button.setFocusTraversable(false);
            if (category.equals(selectedCategory)) {
                button.getStyleClass().add("selected");
            }

            button.setOnAction(e -> {
                selectedCategory = category;
                categoriesBox.getChildren().forEach(node -> node.getStyleClass().remove("selected"));
                button.getStyleClass().add("selected");
                refreshProducts(searchField.getText());
            });

            categoriesBox.getChildren().add(button);
        }
    }

    // =========================
    // ORDER TYPE BUTTONS
    // =========================

    private void createOrderTypeButtons() {
        String[] types = {"Dine In", "Takeaway", "Delivery"};
        String[] icons = {"fth-coffee", "fth-shopping-bag", "fth-truck"};

        for (int i = 0; i < types.length; i++) {
            Button button = new Button(types[i], new FontIcon(icons[i]));
            button.getStyleClass().add("order-type");
            button.setFocusTraversable(false);
            button.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(button, Priority.ALWAYS);

            if (types[i].equals(selectedOrderType)) {
                button.getStyleClass().add("type-selected");
            }

            final String typeName = types[i];
            button.setOnAction(e -> {
                selectedOrderType = typeName;
                orderTypes.getChildren().forEach(node -> node.getStyleClass().remove("type-selected"));
                button.getStyleClass().add("type-selected");
            });

            orderTypes.getChildren().add(button);
        }
    }

    // =========================
    // PRODUCT CARDS
    // =========================

    private VBox createProductCard(MenuItem item) {
        int quantity = cart.getOrDefault(item.getId(), 0);

        VBox card = new VBox(8);
        card.getStyleClass().add("product-card");
        if (quantity > 0) {
            card.getStyleClass().add("product-card-selected");
        }
        card.setPrefWidth(CARD_WIDTH);
        card.setPadding(new Insets(12));

        // --- image (or emoji fallback) ---
        StackPane imageBox = new StackPane();
        imageBox.getStyleClass().add("food-image");
        imageBox.setPrefSize(IMAGE_WIDTH, IMAGE_HEIGHT);
        imageBox.setMinSize(IMAGE_WIDTH, IMAGE_HEIGHT);
        imageBox.getChildren().add(loadFoodImage(item));

        // --- name + category tag ---
        Label name = new Label(item.getName());
        name.getStyleClass().add("product-name");
        name.setWrapText(true);
        name.setMaxWidth(Double.MAX_VALUE);

        Label categoryTag = new Label(item.getCategory());
        categoryTag.getStyleClass().add("product-category");

        Region titleSpacer = new Region();
        HBox.setHgrow(titleSpacer, Priority.ALWAYS);
        HBox titleRow = new HBox(6, name, titleSpacer, categoryTag);
        titleRow.setAlignment(Pos.TOP_LEFT);

        VBox textBox = new VBox(4, titleRow);

        if (item.getDescription() != null && !item.getDescription().isBlank()) {
            Label description = new Label(item.getDescription());
            description.getStyleClass().add("product-description");
            description.setWrapText(true);
            textBox.getChildren().add(description);
        }

        // --- price + quantity stepper ---
        Label price = new Label(String.format("$%.2f", item.getPrice()));
        price.getStyleClass().add("product-price");

        Button minus = new Button("-");
        minus.getStyleClass().add("qty-button");
        minus.setFocusTraversable(false);
        minus.setDisable(quantity == 0);

        Label qtyLabel = new Label(String.valueOf(quantity));
        qtyLabel.getStyleClass().add("quantity-label");

        Button plus = new Button("+");
        plus.getStyleClass().add("qty-button");
        plus.setFocusTraversable(false);

        Region footerSpacer = new Region();
        HBox.setHgrow(footerSpacer, Priority.ALWAYS);
        HBox footer = new HBox(6, price, footerSpacer, minus, qtyLabel, plus);
        footer.setAlignment(Pos.CENTER_LEFT);

        minus.setOnAction(e -> {
            if (quantity <= 1) {
                cart.remove(item.getId());
            } else {
                cart.put(item.getId(), quantity - 1);
            }
            refreshAfterCartChange();
        });

        plus.setOnAction(e -> {
            cart.merge(item.getId(), 1, Integer::sum);
            refreshAfterCartChange();
        });

        card.getChildren().addAll(imageBox, textBox, footer);
        return card;
    }

    /** Loads the dish photo, or returns an emoji label when the image is missing. */
    private Node loadFoodImage(MenuItem item) {
        try {
            String imagePath = Utils.getItemImage(item.getName());
            URL resource = imagePath == null ? null : getClass().getResource(imagePath);

            if (resource != null) {
                ImageView imageView = new ImageView(new Image(resource.toExternalForm()));
                imageView.setFitWidth(IMAGE_WIDTH);
                imageView.setFitHeight(IMAGE_HEIGHT);
                imageView.setPreserveRatio(false);

                // Rounded corners for the photo (JavaFX does not clip images with CSS radius).
                Rectangle clip = new Rectangle(IMAGE_WIDTH, IMAGE_HEIGHT);
                clip.setArcWidth(24);
                clip.setArcHeight(24);
                imageView.setClip(clip);
                return imageView;
            }
        } catch (Exception ignored) {
            // fall through to the emoji placeholder
        }

        Label emoji = new Label(emojiFor(item));
        emoji.getStyleClass().add("food-emoji");
        return emoji;
    }

    private static String emojiFor(MenuItem item) {
        return switch (item.getCategory()) {
            case "Tajine" -> "🍲";
            case "Couscous" -> "🥘";
            case "Grillade" -> "🍖";
            case "Boisson" -> "🥤";
            case "Dessert" -> "🍮";
            case "Salade" -> "🥗";
            case "Entrée" -> "🥣";
            default -> "🍽";
        };
    }

    // =========================
    // REFRESH PRODUCTS / CART
    // =========================

    private void refreshAfterCartChange() {
        refreshCart();
        refreshProducts(searchField.getText());
    }

    private void refreshProducts(String search) {
        productGrid.getChildren().clear();

        String searchText = search == null ? "" : search.toLowerCase().trim();

        menuItems.stream()
                .filter(item -> selectedCategory.equals("All") || item.getCategory().equals(selectedCategory))
                .filter(item -> item.getName().toLowerCase().contains(searchText))
                .forEach(item -> productGrid.getChildren().add(createProductCard(item)));
    }

    private void refreshCart() {
        cartItems.getChildren().clear();

        double subtotal = 0;
        int count = 0;

        for (var entry : cart.entrySet()) {
            MenuItem item = menuById.get(entry.getKey());
            if (item == null) continue;

            int quantity = entry.getValue();
            double lineTotal = item.getPrice() * quantity;
            subtotal += lineTotal;
            count += quantity;

            Label name = new Label(item.getName());
            name.getStyleClass().add("cart-name");

            Label detail = new Label(String.format("%d × $%.2f", quantity, item.getPrice()));
            detail.getStyleClass().add("cart-sub");

            VBox left = new VBox(2, name, detail);
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);

            Label lineTotalLabel = new Label(String.format("$%.2f", lineTotal));
            lineTotalLabel.getStyleClass().add("cart-total");

            HBox row = new HBox(left, spacer, lineTotalLabel);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("cart-item");

            cartItems.getChildren().add(row);
        }

        double tax = subtotal * TAX_RATE;
        double total = subtotal + tax;

        itemCountLabel.setText(String.valueOf(count));
        subtotalLabel.setText(String.format("$%.2f", subtotal));
        taxLabel.setText(String.format("$%.2f", tax));
        totalLabel.setText(String.format("$%.2f", total));
    }

    // =========================
    // PAYMENT -> SAVE ORDER -> CHECKOUT SCREEN
    // =========================

    @FXML
    private void handlePayment() {
        if (cart.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Empty Cart", "Please add products before proceeding.");
            return;
        }

        String customer = customerField.getText().trim();
        if (customer.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Missing Customer", "Please enter the customer name.");
            return;
        }

        int tableNumber = parseTableNumber(tableCombo.getValue());

        List<OrderItem> items = new ArrayList<>();
        for (var entry : cart.entrySet()) {
            MenuItem menuItem = menuById.get(entry.getKey());
            if (menuItem != null) {
                items.add(new OrderItem(0, 0, menuItem, entry.getValue()));
            }
        }

        int orderId = OrderDAO.placeOrder(customer, tableNumber, items);

        if (orderId <= 0) {
            showAlert(Alert.AlertType.ERROR, "Database Error", "Could not place order. Check console.");
            return;
        }

        orderNumberLabel.setText("#" + orderId);
        openCheckout(orderId, customer, tableCombo.getValue(), items);
    }

    private int parseTableNumber(String tableLabel) {
        try {
            return Integer.parseInt(tableLabel.replaceAll("\\D+", ""));
        } catch (Exception e) {
            return 1;
        }
    }

    /** Replaces the scene root with the checkout screen and wires the back/paid callbacks. */
    private void openCheckout(int orderId, String customer, String tableLabel, List<OrderItem> items) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/application/view/checkout.fxml"));
            Parent checkoutRoot = loader.load();
            CheckoutController checkout = loader.getController();

            Scene scene = paymentButton.getScene();
            Parent mainRoot = scene.getRoot();

            checkout.setOrder(orderId, customer, tableLabel, selectedOrderType, items);

            // "Back to Terminal": cancel the order (delete it from the DB) and
            // return to the main screen with the cart still there for editing.
            checkout.setOnBack(() -> {
                if (!OrderDAO.deleteOrder(orderId)) {
                    showAlert(Alert.AlertType.ERROR, "Cancel Failed",
                            "Could not cancel order #" + orderId + ". Check the database connection.");
                    return;
                }
                orderNumberLabel.setText("#New");
                scene.setRoot(mainRoot);
            });

            // "Mark Order as Paid": clear the cart, then return to the main screen.
            checkout.setOnPaid(() -> {
                cart.clear();
                customerField.clear();
                orderNumberLabel.setText("#New");
                refreshCart();
                refreshProducts(searchField.getText());
                scene.setRoot(mainRoot);
            });

            ThemeManager.apply(checkoutRoot);
            scene.setRoot(checkoutRoot);

        } catch (IOException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "Could not open the checkout screen.");
        }
    }

    // =========================
    // ALERT HELPER
    // =========================

    public static void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
