package application.controller;

import application.model.Product;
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
    // PRODUCTS
    // =========================

    private final Map<String, Integer> cart = new LinkedHashMap<>();

    private final List<Product> products = List.of(
        new Product("Grilled Grouper", 200, "Main Course", "🐟", "grilled-grouper.jpg"),
        new Product("Fried Rice & Chicken", 35, "Chinese", "🍚", "fried-rice.jpg"),
        new Product("Chicken Spinach Pasta", 50, "Italian", "🍝", "pasta.jpg"),
        new Product("Grilled Salmon", 100, "Main Course", "🐠", "salmon.jpg"),
        new Product("Fried Calamari", 80, "Seafood", "🦑", "calamari.jpg"),
        new Product("Black Bean Quinoa", 40, "Mexican", "🥗", "quinoa.jpg"),
        new Product("Potato Salad", 90, "Continental", "🥔", "potato.jpg"),
        new Product("Creamy Garlic Skillet", 60, "Italian", "🍲", "skillet.jpg")
    );

    private String selectedCategory = "All Main Course";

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

        tableCombo.getItems().addAll(
            "Table 01",
            "Table 02",
            "Table 03",
            "Table 04"
        );

        tableCombo.setValue("Table 01");

        createCategories();
        createOrderTypes();

        searchField.textProperty().addListener(
            (obs, oldValue, newValue) ->
                refreshProducts(newValue)
        );

        refreshProducts("");
        refreshCart();
    }

    // =========================
    // CATEGORIES
    // =========================

    private void createCategories() {

        String[] categoryNames = {
            "All Main Course",
            "Chinese",
            "Continental",
            "Italian",
            "Mexican",
            "Seafood"
        };

        for (String name : categoryNames) {

            Button button = new Button(name);

            button.getStyleClass().add("category-button");

            if (name.equals(selectedCategory)) {
                button.getStyleClass().add("selected");
            }

            button.setOnAction(e -> {

                selectedCategory = name;

                categoriesBox.getChildren().forEach(node ->
                    node.getStyleClass().remove("selected")
                );

                button.getStyleClass().add("selected");

                refreshProducts(searchField.getText());
            });

            categoriesBox.getChildren().add(button);
        }
    }

    // =========================
    // ORDER TYPES
    // =========================

    private void createOrderTypes() {

        for (String type : List.of(
            "DINE IN",
            "TAKEAWAY",
            "DELIVERY"
        )) {

            Button button = new Button(type);

            button.getStyleClass().add("order-type");

            if (type.equals("TAKEAWAY")) {
                button.getStyleClass().add("type-selected");
            }

            button.setMaxWidth(Double.MAX_VALUE);

            HBox.setHgrow(button, Priority.ALWAYS);

            button.setOnAction(e -> {

                orderTypes.getChildren().forEach(node ->
                    node.getStyleClass().remove("type-selected")
                );

                button.getStyleClass().add("type-selected");
            });

            orderTypes.getChildren().add(button);
        }
    }

    // =========================
    // PRODUCT CARDS
    // =========================

    private VBox createProductCard(Product product) {

        VBox card = new VBox(9);

        card.getStyleClass().add("product-card");

        card.setPrefWidth(190);
        card.setPadding(new Insets(12));

        StackPane imageContainer = new StackPane();

        imageContainer.getStyleClass().add("food-image");
        imageContainer.setPrefHeight(145);
        imageContainer.setMaxWidth(Double.MAX_VALUE);

        try {

            var resource = getClass().getResource(
                "/images/" + product.image()
            );

            if (resource != null) {

                ImageView image = new ImageView(
                    new Image(resource.toExternalForm())
                );

                image.setFitWidth(166);
                image.setFitHeight(145);
                image.setPreserveRatio(false);

                imageContainer.getChildren().add(image);

            } else {

                imageContainer.getChildren().add(
                    new Label(product.emoji())
                );
            }

        } catch (Exception ex) {

            imageContainer.getChildren().add(
                new Label(product.emoji())
            );
        }

        Label name = new Label(product.name());

        name.getStyleClass().add("product-name");
        name.setMaxWidth(Double.MAX_VALUE);
        name.setWrapText(true);

        Label price = new Label(String.format("$%.2f", product.price()));

        price.getStyleClass().add("product-price");

        Button add = new Button("+");

        add.getStyleClass().add("add-button");

        Label quantity = new Label(
            String.valueOf(cart.getOrDefault(product.name(), 0))
        );

        quantity.getStyleClass().add("quantity-label");

        Region spacer = new Region();

        HBox footer = new HBox(
            8, price, spacer, quantity, add
        );

        footer.setAlignment(Pos.CENTER_LEFT);

        HBox.setHgrow(spacer, Priority.ALWAYS);

        add.setOnAction(e -> {

            cart.merge(product.name(), 1, Integer::sum);

            refreshCart();
            refreshProducts(searchField.getText());
        });

        card.getChildren().addAll(
            imageContainer,
            name,
            footer
        );

        return card;
    }

    // =========================
    // REFRESH PRODUCTS
    // =========================

    private void refreshProducts(String search) {

        productGrid.getChildren().clear();

        products.stream()

            .filter(p ->
                selectedCategory.equals("All Main Course")
                || p.category().equals(selectedCategory)
            )

            .filter(p ->
                p.name().toLowerCase().contains(
                    search.toLowerCase().trim()
                )
            )

            .forEach(p ->
                productGrid.getChildren().add(
                    createProductCard(p)
                )
            );
    }

    // =========================
    // REFRESH CART
    // =========================

    private void refreshCart() {

        cartItems.getChildren().clear();

        double subtotal = 0;
        int count = 0;

        for (var entry : cart.entrySet()) {

            Product product = products.stream()
                .filter(p -> p.name().equals(entry.getKey()))
                .findFirst()
                .orElse(null);

            if (product == null) continue;

            int quantity = entry.getValue();

            subtotal += product.price() * quantity;
            count += quantity;

            // Product name
            Label name = new Label(product.name());

            name.getStyleClass().add("cart-name");

            // Price
            Label price = new Label(
                String.format("$%.2f x %d", product.price(), quantity)
            );

            price.getStyleClass().add("cart-price");

            // Quantity buttons
            Button minus = new Button("−");
            Button plus = new Button("+");
            Button remove = new Button("×");

            minus.getStyleClass().add("quantity-button");
            plus.getStyleClass().add("quantity-button");
            remove.getStyleClass().add("remove-button");

            Label qty = new Label(String.valueOf(quantity));

            qty.getStyleClass().add("quantity-label");

            HBox controls = new HBox(
                8, minus, qty, plus
            );

            controls.setAlignment(Pos.CENTER_RIGHT);

            VBox details = new VBox(7, name, price);

            HBox.setHgrow(details, Priority.ALWAYS);

            HBox card = new HBox(
                10, details, controls, remove
            );

            card.setAlignment(Pos.CENTER_LEFT);
            card.getStyleClass().add("cart-card");
            card.setPadding(new Insets(12));

            // Decrease quantity
            minus.setOnAction(e -> {

                if (quantity <= 1) {
                    cart.remove(product.name());
                } else {
                    cart.put(product.name(), quantity - 1);
                }

                refreshCart();
                refreshProducts(searchField.getText());
            });

            // Increase quantity
            plus.setOnAction(e -> {

                cart.put(product.name(), quantity + 1);

                refreshCart();
                refreshProducts(searchField.getText());
            });

            // Remove product
            remove.setOnAction(e -> {

                cart.remove(product.name());

                refreshCart();
                refreshProducts(searchField.getText());
            });

            cartItems.getChildren().add(card);
        }

        // Calculate totals
        double tax = subtotal * TAX_RATE;
        double total = subtotal + tax;

        itemCountLabel.setText(String.valueOf(count));

        subtotalLabel.setText(
            String.format("$%.2f", subtotal)
        );

        taxLabel.setText(
            String.format("$%.2f", tax)
        );

        totalLabel.setText(
            String.format("$%.2f", total)
        );
    }

    // =========================
    // PAYMENT
    // =========================

    @FXML
    private void handlePayment() {

        if (cart.isEmpty()) {

            showAlert(
                "Empty Cart",
                "Please add products before proceeding to payment."
            );

            return;
        }

        String customer = customerField.getText().trim();

        if (customer.isEmpty()) {

            showAlert(
                "Missing Customer",
                "Please enter the customer name."
            );

            return;
        }

        String table = tableCombo.getValue();

        Alert alert = new Alert(Alert.AlertType.INFORMATION);

        alert.setTitle("Payment");
        alert.setHeaderText("Order Ready");

        alert.setContentText(
            "Customer: " + customer +
            "\nTable: " + table +
            "\nTotal: " + totalLabel.getText()
        );

        alert.showAndWait();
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
