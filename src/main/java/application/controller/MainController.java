package application.controller;

import application.db.OrderDAO;
import application.model.MenuItem;
import application.model.OrderItem;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;

import java.util.*;

public class MainController {

    // =========================
    // STATE
    // =========================

    /** cart: menuItemId -> quantity */
    private final Map<Integer, Integer> cart = new LinkedHashMap<>();

    /** loaded from DB on initialize() */
    private final List<MenuItem> menuItems = new ArrayList<>();

    /** fast lookup: id -> MenuItem */
    private final Map<Integer, MenuItem> menuById = new HashMap<>();

    private String selectedCategory = "All";

    private static final double TAX_RATE = 0.10;

    // =========================
    // FXML COMPONENTS
    // =========================

    @FXML private TextField searchField;
    @FXML private FlowPane productGrid;
    @FXML private HBox categoriesBox;
    @FXML private HBox orderTypes;
    @FXML private VBox cartItems;
    @FXML private ComboBox<String> tableCombo;
    @FXML private TextField customerField;
    @FXML private Label itemCountLabel;
    @FXML private Label subtotalLabel;
    @FXML private Label taxLabel;
    @FXML private Label totalLabel;

    // =========================
    // INITIALIZE
    // =========================

    @FXML
    public void initialize() {

        tableCombo.getItems().addAll("Table 01", "Table 02", "Table 03", "Table 04");
        tableCombo.setValue("Table 01");

        loadMenuFromDb();        // <-- DB call replaces hardcoded list

        createCategories();
        createOrderTypes();

        searchField.textProperty().addListener(
            (obs, oldValue, newValue) -> refreshProducts(newValue)
        );

        refreshProducts("");
        refreshCart();
    }

    // =========================
    // LOAD FROM DB
    // =========================

    private void loadMenuFromDb() {
        List<MenuItem> list = OrderDAO.getAllMenuItems();
        menuItems.clear();
        menuById.clear();
        for (MenuItem m : list) {
            menuItems.add(m);
            menuById.put(m.getId(), m);
        }
    }

    // =========================
    // EMOJI (display-only, based on category)
    // =========================

    private static String emojiFor(MenuItem item) {
        return switch (item.getCategory()) {
            case "Tajine"   -> "🍲";
            case "Couscous" -> "🥘";
            case "Grillade" -> "🍖";
            case "Boisson"  -> "🥤";
            case "Dessert"  -> "🍮";
            case "Salade"   -> "🥗";
            case "Entrée"   -> "🥣";
            default         -> "🍽";
        };
    }

    // =========================
    // CATEGORIES (built from DB data)
    // =========================

    private void createCategories() {

        LinkedHashSet<String> cats = new LinkedHashSet<>();
        cats.add("All");
        menuItems.forEach(m -> cats.add(m.getCategory()));

        for (String name : cats) {

            Button button = new Button(name);
            button.getStyleClass().add("category-button");

            if (name.equals(selectedCategory)) {
                button.getStyleClass().add("selected");
            }

            button.setOnAction(e -> {
                selectedCategory = name;
                categoriesBox.getChildren().forEach(n ->
                    n.getStyleClass().remove("selected")
                );
                button.getStyleClass().add("selected");
                refreshProducts(searchField.getText());
            });

            categoriesBox.getChildren().add(button);
        }
    }

    // =========================
    // ORDER TYPES (unchanged)
    // =========================

    private void createOrderTypes() {
        for (String type : List.of("DINE IN", "TAKEAWAY", "DELIVERY")) {
            Button button = new Button(type);
            button.getStyleClass().add("order-type");
            if (type.equals("DINE IN")) button.getStyleClass().add("type-selected");
            button.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(button, Priority.ALWAYS);

            button.setOnAction(e -> {
                orderTypes.getChildren().forEach(n ->
                    n.getStyleClass().remove("type-selected")
                );
                button.getStyleClass().add("type-selected");
            });

            orderTypes.getChildren().add(button);
        }
    }

    // =========================
    // PRODUCT CARD (now takes MenuItem)
    // =========================

    private VBox createProductCard(MenuItem item) {

        VBox card = new VBox(9);
        card.getStyleClass().add("product-card");
        card.setPrefWidth(190);
        card.setPadding(new Insets(12));

        StackPane imageContainer = new StackPane();
        imageContainer.getStyleClass().add("food-image");
        imageContainer.setPrefHeight(145);
        imageContainer.setMaxWidth(Double.MAX_VALUE);

     // Try image file using Utils; fallback to emoji
        try {
            String imagePath = Utils.getItemImage(item.getName());
            if (imagePath != null) {
                var res = getClass().getResource(imagePath);
                if (res != null) {
                    ImageView iv = new ImageView(new Image(res.toExternalForm()));
                    iv.setFitWidth(166);
                    iv.setFitHeight(145);
                    iv.setPreserveRatio(false);
                    imageContainer.getChildren().add(iv);
                } else {
                    imageContainer.getChildren().add(new Label(emojiFor(item)));
                }
            } else {
                imageContainer.getChildren().add(new Label(emojiFor(item)));
            }
        } catch (Exception ex) {
            imageContainer.getChildren().add(new Label(emojiFor(item)));
        }

        Label name = new Label(item.getName());
        name.getStyleClass().add("product-name");
        name.setMaxWidth(Double.MAX_VALUE);
        name.setWrapText(true);

        Label price = new Label(String.format("$%.2f", item.getPrice()));
        price.getStyleClass().add("product-price");

        Button add = new Button("+");
        add.getStyleClass().add("add-button");

        Label qty = new Label(String.valueOf(cart.getOrDefault(item.getId(), 0)));
        qty.getStyleClass().add("quantity-label");

        Region spacer = new Region();
        HBox footer = new HBox(8, price, spacer, qty, add);
        footer.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(spacer, Priority.ALWAYS);

        add.setOnAction(e -> {
            cart.merge(item.getId(), 1, Integer::sum);
            refreshCart();
            refreshProducts(searchField.getText());
        });

        card.getChildren().addAll(imageContainer, name, footer);
        return card;
    }

    // =========================
    // REFRESH PRODUCTS
    // =========================

    private void refreshProducts(String search) {
        productGrid.getChildren().clear();

        menuItems.stream()
            .filter(m -> selectedCategory.equals("All")
                      || m.getCategory().equals(selectedCategory))
            .filter(m -> m.getName().toLowerCase()
                      .contains(search.toLowerCase().trim()))
            .forEach(m -> productGrid.getChildren().add(createProductCard(m)));
    }

    // =========================
    // REFRESH CART
    // =========================

    private void refreshCart() {
        cartItems.getChildren().clear();

        double subtotal = 0;
        int count = 0;

        for (var entry : cart.entrySet()) {

            MenuItem item = menuById.get(entry.getKey());
            if (item == null) continue;

            int quantity = entry.getValue();
            subtotal += item.getPrice() * quantity;
            count += quantity;

            Label name = new Label(item.getName());
            name.getStyleClass().add("cart-name");

            Label price = new Label(
                String.format("$%.2f x %d", item.getPrice(), quantity)
            );
            price.getStyleClass().add("cart-price");

            Button minus = new Button("−");
            Button plus  = new Button("+");
            Button remove = new Button("×");

            minus.getStyleClass().add("quantity-button");
            plus.getStyleClass().add("quantity-button");
            remove.getStyleClass().add("remove-button");

            Label qty = new Label(String.valueOf(quantity));
            qty.getStyleClass().add("quantity-label");

            HBox controls = new HBox(8, minus, qty, plus);
            controls.setAlignment(Pos.CENTER_RIGHT);

            VBox details = new VBox(7, name, price);
            HBox.setHgrow(details, Priority.ALWAYS);

            HBox card = new HBox(10, details, controls, remove);
            card.setAlignment(Pos.CENTER_LEFT);
            card.getStyleClass().add("cart-card");
            card.setPadding(new Insets(12));

            minus.setOnAction(e -> {
                if (quantity <= 1) cart.remove(item.getId());
                else cart.put(item.getId(), quantity - 1);
                refreshCart();
                refreshProducts(searchField.getText());
            });

            plus.setOnAction(e -> {
                cart.put(item.getId(), quantity + 1);
                refreshCart();
                refreshProducts(searchField.getText());
            });

            remove.setOnAction(e -> {
                cart.remove(item.getId());
                refreshCart();
                refreshProducts(searchField.getText());
            });

            cartItems.getChildren().add(card);
        }

        double tax = subtotal * TAX_RATE;
        double total = subtotal + tax;

        itemCountLabel.setText(String.valueOf(count));
        subtotalLabel.setText(String.format("$%.2f", subtotal));
        taxLabel.setText(String.format("$%.2f", tax));
        totalLabel.setText(String.format("$%.2f", total));
    }

    // =========================
    // PAYMENT  →  INSERT INTO DB
    // =========================

    @FXML
    private void handlePayment() {

        if (cart.isEmpty()) {
            showAlert("Empty Cart", "Please add products before proceeding.");
            return;
        }

        String customer = customerField.getText().trim();
        if (customer.isEmpty()) {
            showAlert("Missing Customer", "Please enter the customer name.");
            return;
        }

        // "Table 03" -> 3
        int tableNumber;
        try {
            tableNumber = Integer.parseInt(
                tableCombo.getValue().replaceAll("\\D+", "")
            );
        } catch (Exception e) {
            tableNumber = 1;
        }

        // Build OrderItem list directly from MenuItem objects
        List<OrderItem> items = new ArrayList<>();
        for (var entry : cart.entrySet()) {
            MenuItem m = menuById.get(entry.getKey());
            if (m == null) continue;
            items.add(new OrderItem(0, 0, m, entry.getValue()));
        }

        int orderId = OrderDAO.placeOrder(customer, tableNumber, items);

        if (orderId > 0) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("Order Placed");
            alert.setHeaderText("Order #" + orderId + " sent to kitchen 👨‍🍳");
            alert.setContentText(
                "Customer: " + customer +
                "\nTable: " + tableCombo.getValue() +
                "\nTotal: " + totalLabel.getText()
            );
            alert.showAndWait();

            // Reset for next customer
            cart.clear();
            customerField.clear();
            refreshCart();
            refreshProducts(searchField.getText());
        } else {
            showAlert("Database Error", "Could not place order. Check console.");
        }
    }

    // =========================
    // ALERT
    // =========================

    private void showAlert(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}