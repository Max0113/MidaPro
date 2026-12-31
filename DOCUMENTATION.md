# MidaPro — Full Project Documentation

Restaurant Point-of-Sale (POS) desktop application built with **Java 17 + JavaFX 21 + Maven + MySQL**.

This document explains **every part of the project**: what each folder/class/FXML/asset does, how the libraries are used, how data flows from the menu screen to the database, and how the UI theming works. It is written so it can be used directly to prepare a project defense/presentation.

---

## 1. What the application does

MidaPro is a restaurant POS that runs on both the cashier device and the kitchen (chef) device. Both screens live in the same program and are selected with a 4-digit PIN:

0. **PIN entry screen** (`pin.fxml` — first screen when the app starts)
   - White rounded sign-in card on the cream background.
   - Left side: terminal title, two selectable staff cards (Yassin — Cashier, Youness — Chef), shift info and demo PINs.
   - Right side: "Signing in as …" + role badge, 4 PIN dots, 3×4 keypad (1–9, Clear, 0, backspace), and **Unlock Terminal**.
   - `1234` opens the cashier Orders Terminal (`main.fxml`); `4321` opens the chef Active Orders screen (`chef_orders.fxml`); any other PIN shows an error.
   - Follows the saved light/dark preference; no theme toggle on this screen.

1. **Main terminal screen** (`main.fxml`)
   - Shows the restaurant menu loaded from MySQL as cards (photo, name, description, category tag, price).
   - Categories are generated dynamically from the database categories.
   - Live search by item name.
   - Each card has a `− / quantity / +` stepper that updates the cart.
   - Right panel holds the order: table selection, customer name, order type (Dine In / Takeaway / Delivery), live cart rows, summary (item count, subtotal, 10% tax, total), and **Proceed to Payment**.
   - Sidebar has navigation icons and a **dark/light mode toggle** at the bottom.

2. **Checkout screen** (`checkout.fxml`)
   - Opens after the order is saved to the database.
   - Left card: order items, discount `%`, split-bill stepper, tip chips (0/10/15/20%), and totals box (Subtotal, Discount, Tax 10%, Tip, Total Due).
   - Right card: payment method (Cash / Card / Cash + Card), cash tendered, change due (green), quick cash buttons (`Exact`, rounded `$10` increments), receipt delivery controls (Print / Email), and **Mark Order as Paid**.
   - **Back to Terminal** cancels the order (deletes it and its items from the database) and returns to the main screen without losing the cart.
   - **Mark Order as Paid** validates the payment, saves payment details to MySQL, shows a confirmation, clears the cart and returns to the main screen.

3. **Chef Active Orders screen** (`chef_orders.fxml`)
   - Reads **only paid orders** (`is_paid = TRUE`) and their items from the shared `restaurant_db`.
   - Header with subtitle, status filter chips (All, Paid, Prepared, Ready), and Type/Table dropdown filters.
   - One card per order: `#id`, location chip (`Table 01` / `Counter`), status badge, `Type • age • customer`, item lines with line totals, order total, and a small next-step hint.
   - Clicking a card moves the order forward:
     - **Paid** → click → **Prepared** (writes `PREPARING`)
     - **Prepared** → click → **Ready** (writes `DONE`)
     - **Ready** is the final chef status (no further click).
   - Status mapping when loading a paid order: DB `NEW` → Paid, `PREPARING` → Prepared, `DONE`/`READY` → Ready. No new DB migration needed.
   - Auto-polling: a 2-second `Timeline` re-reads paid orders from MySQL so a paid cashier order appears automatically without refreshing.

4. **Dark mode**
   - Toggle button at the bottom of the sidebar.
   - Implemented with JavaFX **looked-up CSS colors**: one set of variables for light mode, one override for `.root.dark`.
   - The choice is remembered between launches with `java.util.prefs.Preferences`.

5. **Persistence (MySQL)**
   - Menu items are read from `menu_items`.
   - Orders are inserted into `orders` + `order_items` in a single transaction when **Proceed to Payment** is clicked.
   - Payment details are written to `orders` when **Mark Order as Paid** is clicked.

---

## 2. Project structure

```
MidaPro/
├── pom.xml                          Maven build: dependencies + JavaFX plugin
├── mvnw / mvnw.cmd                  Maven Wrapper (no local Maven install needed)
├── README.md                        Short project overview (partly outdated — see this doc)
├── DOCUMENTATION.md                 This file
└── src/main/
    ├── java/
    │   ├── module-info.java         Java module declaration
    │   └── application/
    │       ├── Launcher.java        main() entry point
    │       ├── MainApp.java         JavaFX Application: loads fonts, PIN FXML + CSS
    │       ├── controller/
    │       │   ├── PinController.java         PIN keypad, staff selection, routes to cashier/chef
    │       │   ├── MainController.java        Main POS (cashier) screen logic
    │       │   ├── CheckoutController.java    Payment & Checkout screen logic
    │       │   └── ChefOrdersController.java  Chef Active Orders screen logic
    │       ├── model/
    │       │   ├── MenuItem.java            Dish from menu_items table
    │       │   ├── Order.java               Order row + payment fields + items + totals
    │       │   ├── OrderItem.java           One line of an order (MenuItem + quantity)
    │       │   ├── OrderStatus.java         enum NEW / PREPARING / READY / SERVED / PAID
    │       │   ├── PaymentDetails.java      record with checkout payment values
    │       │   └── Product.java             Legacy unused record
    │       ├── db/
    │       │   ├── DBConnection.java        JDBC URL/user/password + getConnection()
    │       │   ├── OrderDAO.java            All SQL queries (menu, orders, payment)
    │       │   └── TestDB.java              Small standalone DB connection tester
    │       ├── util/
    │       │   ├── ThemeManager.java        Dark/light mode state + apply/toggle/persist
    │       │   └── Utils.java               Dish name -> image resource path
    │       └── migrations/
    │           ├── initiation_database_20261207.sql   Creates DB + tables + sample menu
    │           └── migration_20261227_design.sql      Adds description + payment columns
    └── resources/
        └── application/
            ├── view/
            │   ├── pin.fxml         PIN sign-in screen (startup)
            │   ├── main.fxml        Main cashier terminal layout
            │   ├── checkout.fxml    Payment & Checkout layout
            │   └── chef_orders.fxml Chef Active Orders layout
            ├── style/
            │   └── application.css  Theme tokens, dark mode, all component styles
            ├── fonts/
            │   ├── Poppins-Regular.ttf
            │   ├── Poppins-Medium.ttf
            │   ├── Poppins-SemiBold.ttf
            │   └── Poppins-Bold.ttf
            └── assets/images/       Dish JPGs named after slugified dish names
```

---

## 3. Build & dependencies (`pom.xml`)

| Item | Value | Purpose |
| --- | --- | --- |
| Group / Artifact / Version | `com.example` / `MidaPro` / `1.0-SNAPSHOT` | Maven coordinates |
| Compiler release | Java 17 | Language/bytecode target |
| JavaFX version | 21.0.6 | UI toolkit |
| JUnit | 5.12.1 | Test framework (declared, no tests written yet) |
| MySQL Connector/J | 8.4.0 | JDBC driver for MySQL |
| JavaFX Maven Plugin | 0.0.8 | `mvnw javafx:run` launches `application.Launcher` |
| Maven Compiler Plugin | 3.13.0 | Compiles with `release=17` |

### Libraries declared in `pom.xml`

**Actually used in the code:**

| Library | Where it is used | Explanation |
| --- | --- | --- |
| `javafx-controls` | All screens | Buttons, Labels, TextFields, ComboBox, ScrollPane, FXML controls |
| `javafx-fxml` | `MainApp`, controllers, FXML files | Loads `main.fxml` / `checkout.fxml`, `@FXML` injection and event handlers |
| `ikonli-javafx` | `main.fxml`, `checkout.fxml`, controllers | `FontIcon` node that renders icon font glyphs |
| `ikonli-feather-pack` | All icon literals `fth-*` | Provides the Feather outline icon set + its `feather.ttf` font |
| `mysql-connector-j` | `DBConnection`, `OrderDAO` | MySQL JDBC driver |

**Declared on the classpath/module path but not yet used by code:**

| Library | Intended use |
| --- | --- |
| `javafx-web`, `javafx-swing`, `javafx-media` | Only required in `module-info.java`; not used in screens |
| `controlsfx` | Extra JavaFX controls (not imported yet) |
| `formsfx-core` | Form generation/validation (not imported yet) |
| `validatorfx` | Field validation (not imported yet; validation is manual in controllers) |
| `bootstrapfx-core` | Bootstrap-like CSS classes (not used; custom CSS is used instead) |
| `junit-jupiter-api` / `engine` | For unit tests when added (`src/test` does not exist yet) |

> Why keep unused libraries? They were part of the initial project template and can be used in future features. They do not change current behavior. Mention this honestly if asked.

---

## 4. `module-info.java`

```java
module application {
    requires javafx.controls;
    requires javafx.fxml;
    requires javafx.web;
    requires org.controlsfx.controls;
    requires com.dlsc.formsfx;
    requires net.synedra.validatorfx;
    requires org.kordamp.ikonli.javafx;
    requires org.kordamp.ikonli.feather;
    requires org.kordamp.ikonli.core;
    requires org.kordamp.bootstrapfx.core;
    requires java.sql;
    requires java.prefs;
    opens application to javafx.fxml;
    exports application;
    exports application.controller;
    opens application.controller to javafx.fxml;
    exports application.model;
    opens application.model to javafx.fxml;
}
```

- `requires` declares which modules this app needs (JavaFX, Ikonli, JDBC, Preferences).
- `opens application to javafx.fxml` lets JavaFX instantiate `Launcher`/`MainApp`/`Application` subclass via reflection.
- `opens application.controller to javafx.fxml` lets `FXMLLoader` create `MainController` and `CheckoutController` and inject `@FXML` fields/methods.
- `exports application.controller` and `application.model` make those packages accessible to the module system and tools.
- Because the app is modular, it must be launched with JavaFX on the module path (use the `javafx:run` Maven goal or an Eclipse run configuration with JavaFX modules).

---

## 5. Entry points

### `application.Launcher`
```java
public static void main(String[] args) {
    Application.launch(MainApp.class, args);
}
```
Plain `main` class. Needed when JavaFX is on the module path/classpath in certain setups; `pom.xml` configures `mainClass = application/application.Launcher`.

### `application.MainApp`
Extends `javafx.application.Application`.

`start(Stage)`:
1. `loadFonts()` — loads the four Poppins `.ttf` files from `/application/fonts/` with `Font.loadFont(stream, 12)` so Poppins is available to CSS without installing it.
2. Loads `/application/view/pin.fxml` with `FXMLLoader`.
3. Creates the `Scene` at 1280×800 and adds `/application/style/application.css`.
4. `ThemeManager.apply(root)` — adds `dark` style class if the saved preference is dark.
5. Sets window title `Restaurant POS — Select Terminal`, minimum size 1100×700, and shows the stage.

---

## 6. Models (`application.model`)

### `MenuItem`
Represents one row of `menu_items`.
- Fields: `int id`, `String name`, `double price`, `String category`, `String description`, `boolean available`, `String imagePath`.
- Full constructor `(id, name, price, category, description, available, imagePath)`, empty constructor, getters/setters, `toString()`.

### `OrderItem`
One line in an order (join between an order and a dish).
- Fields: `int id`, `int orderId`, `MenuItem menuItem`, `int quantity`.
- `getSubtotal()` returns `menuItem.getPrice() * quantity`.
- Used both for cart→checkout transfer (`orderId = 0`) and for rows read back from DB.

### `Order`
Represents an `orders` row, used by the chef Active Orders screen.
- Fields: `int id`, `String customerName`, `int tableNumber`, `OrderStatus status`, `LocalDateTime createdAt`, `String paymentMethod`, `double discountPercent`, `double tipPercent`, `List<OrderItem> items`.
- Keeps the original 5-argument constructor and adds an 8-argument constructor with payment fields.
- Helpers: `getLocationLabel()` (`Table 01` / `Counter`), `getOrderTypeLabel()` (`Dine In` / `Takeaway`), `getAgeText()` (`2m ago`), `getCustomerDisplay()`, `getSubtotal()`, and `getTotal()` (discount → 10% tax → tip, same as checkout).

### `OrderStatus`
Enum for the chef screen only: `PAID` ("Paid"), `PREPARING` ("Prepared"), `READY` ("Ready").
- `fromDatabase(dbStatus, isPaid)`:
  - `isPaid = FALSE` → `null` (not shown to the chef).
  - `isPaid = TRUE` + DB `NEW` → `PAID`.
  - `isPaid = TRUE` + DB `PREPARING` → `PREPARING` (displayed as Prepared).
  - `isPaid = TRUE` + DB `DONE`/`READY` → `READY`.
- The MySQL column remains `ENUM('NEW','PREPARING','DONE')`; no schema change is needed because translation happens in Java.

### `PaymentDetails` (Java record)
Immutable bundle passed from `CheckoutController` to `OrderDAO.markOrderPaid`:
```java
public record PaymentDetails(
    String paymentMethod,
    double discountPercent,
    int splitBill,
    double tipPercent,
    double cashTendered
) {}
```
A `record` was chosen to show modern Java and keep the data class short (no boilerplate getters/setters).

### `Product` (legacy)
Old record `(name, price, category, emoji, image)` from the pre-database version. Currently unused; can be deleted safely later.

---

## 7. Database layer (`application.db`)

### `DBConnection`
- Constants:
  - `URL = jdbc:mysql://localhost:3306/restaurant_db?useSSL=false&serverTimezone=UTC`
  - `USER = root`, `PASS = ""`
- `getConnection()` returns a new `Connection` via `DriverManager`.
- Called by every DAO method in try-with-resources, so connections close automatically.
- For production/real deployment, credentials should come from environment/config; hardcoded values are acceptable for coursework/demo.

### `OrderDAO`
Static methods. Every method catches `SQLException`, prints stack trace, and returns a safe fallback (empty list / `-1` / `false`), so UI code does not crash on DB errors.

| Method | SQL | Used by | Purpose |
| --- | --- | --- | --- |
| `getAllMenuItems()` | `SELECT id, name, price, category, description, is_available, image_path FROM menu_items WHERE is_available = TRUE ORDER BY category, name` | `MainController.loadMenuFromDb()` | Loads visible menu at startup |
| `placeOrder(customerName, tableNumber, items)` | Transaction: `INSERT INTO orders (customer_name, table_number, status) VALUES (?, ?, 'NEW')`, read generated id, then batch `INSERT INTO order_items (order_id, menu_item_id, quantity)` and `commit()` | `MainController.handlePayment()` | Saves the cart as an order and returns its new id (or `-1`) |
| `getAllOrdersWithItems()` | Two queries: paid orders only (`WHERE is_paid = TRUE`, newest first) and all order lines joined with `menu_items`; lines attached in memory | `ChefOrdersController.loadOrders()` | Loads paid orders + items for the chef screen |
| `getOrdersByStatus(status)` | `SELECT id, customer_name, table_number, status, created_at FROM orders WHERE status = ? ORDER BY created_at ASC` | Available helper | Lists orders for kitchen |
| `getItemsForOrder(orderId)` | `SELECT ... FROM order_items oi JOIN menu_items mi ON mi.id = oi.menu_item_id WHERE oi.order_id = ?` | Available helper | Loads items of one order |
| `updateStatus(orderId, newStatus)` | `UPDATE orders SET status = ? WHERE id = ?` (maps `READY` → SQL `DONE`, `PAID` → SQL `NEW`) | `ChefOrdersController.advanceOrderStatus()` | Changes kitchen status (Paid → Prepared → Ready) |
| `deleteOrder(orderId)` | `DELETE FROM orders WHERE id = ?` | `MainController` checkout `onBack` | Cancels an order when leaving checkout; `order_items` rows cascade-delete |
| `markOrderPaid(orderId, payment)` | `UPDATE orders SET is_paid = TRUE, payment_method = ?, discount_percent = ?, tip_percent = ?, split_bill = ?, cash_tendered = ? WHERE id = ?` | `CheckoutController.handleMarkPaid()` | Saves payment information |

Why transaction in `placeOrder`? If inserting an item fails, the order header would be left without items. `setAutoCommit(false)` + `commit()`/`rollback()` ensures the order is all-or-nothing.

`PreparedStatement` with `?` placeholders is used everywhere user input is written — prevents SQL injection.

### `TestDB`
A standalone `main` class that connects and prints the contents of `menu_items`. Useful to verify MySQL connection independently of JavaFX. Not referenced by the application.

### Database schema

`initiation_database_20261207.sql` (initial setup):
- Creates database `restaurant_db` (utf8mb4).
- `menu_items(id PK AI, name, price DECIMAL(8,2), category, is_available BOOLEAN DEFAULT TRUE, image_path)`.
- `orders(id PK AI, customer_name, table_number, status ENUM('NEW','PREPARING','DONE') DEFAULT 'NEW', created_at DATETIME DEFAULT CURRENT_TIMESTAMP)`.
- `order_items(id PK AI, order_id FK→orders ON DELETE CASCADE, menu_item_id FK→menu_items, quantity DEFAULT 1)`.
- Inserts 6 sample menu rows.

`migration_20261227_design.sql` (design update — must be run once on an existing database):
- `menu_items.description VARCHAR(255)`.
- `orders`: `is_paid`, `payment_method`, `discount_percent`, `tip_percent`, `split_bill`, `cash_tendered`.

> **Setup order:** run `initiation_database_20261207.sql` first (new machines), then `migration_20261227_design.sql`. If an old menu has no descriptions, cards simply omit the description line until you fill `description` values.

---

## 8. Utilities (`application.util`)

### `ThemeManager`
- Static state: `dark` boolean initialized from `Preferences.userNodeForPackage(ThemeManager.class).getBoolean("darkMode", false)`.
- `isDark()` returns current mode.
- `apply(Parent root)`: adds/removes style class `dark` on the screen root. CSS rules under `.root.dark` then override the color variables.
- `toggle(Parent root)`: flips mode, persists it with `Preferences`, re-applies.
- `Preferences` stores values in the OS user registry/config automatically — no extra file code needed.

### `Utils`
- `getItemImage(String name)` converts dish name to image path:
  - lowercase, strip accents (`é→e`, `ç→c`, etc.), remove apostrophes, replace any non-alphanumeric run with `_`.
  - Example: `"Tajine Poulet Citron"` → `/application/assets/images/tajine_poulet_citron.jpg`.
- `MainController.loadFoodImage()` checks `getClass().getResource(path)`; if non-null displays the photo, otherwise shows a category emoji.

---

## 9. Main screen (`main.fxml` + `MainController`)

### FXML layout (`src/main/resources/application/view/main.fxml`)

Root: `BorderPane fx:id="root"` with style class `app`. CSS is added by `MainApp` (not in FXML) so `ThemeManager` can work on the root before/after scene creation.

Inside `<center>` is a horizontal `HBox` of three areas:

| Area | Node | Main fx:id / style class | Contents |
| --- | --- | --- | --- |
| Sidebar | `VBox styleClass="sidebar"` width 76 | nav buttons; `themeToggleButton`; `themeToggleIcon` | Logo (`fth-coffee`), 7 icon buttons (first has `active`), spacer, dark-mode toggle |
| Menu panel | `VBox styleClass="menu-panel"` (grows) | `availableCountLabel`, `searchField`, `categoriesBox`, `productGrid` | Header (title, item count, search box), category chips container, `ScrollPane` with `FlowPane` product grid |
| Order panel | `VBox styleClass="order-panel"` width 360 | `orderNumberLabel`, `tableCombo`, `customerField`, `orderTypes`, `cartItems`, `itemCountLabel`, `subtotalLabel`, `taxLabel`, `totalLabel`, `paymentButton` | Order header, table ComboBox, customer TextField, order-type container, cart `ScrollPane`+`VBox`, summary box, orange payment button |

Important FXML details:
- `onAction="#toggleTheme"` calls `MainController.toggleTheme()`.
- `onAction="#handlePayment"` calls `MainController.handlePayment()`.
- Each `FontIcon` inside a `Button` is wrapped in `<graphic>...</graphic>` (required for Button to display it).
- `text="\$0.00"` is escaped with `\` because `$` in FXML starts an expression.
- In `checkout.fxml`, multiple CSS classes use **comma-separated** syntax: `styleClass="pill-input, cash-input"`. Spaces would create one invalid class name and the styles would not apply.
- Containers like `categoriesBox`, `orderTypes`, `cartItems`, `productGrid` are empty in FXML; rows/buttons/cards are built dynamically in Java.

### `MainController`

State:
- `Map<Integer,Integer> cart` — `LinkedHashMap` preserving insertion order; key = `menu_items.id`, value = quantity.
- `List<MenuItem> menuItems` — loaded from DB.
- `Map<Integer,MenuItem> menuById` — O(1) lookup.
- `selectedCategory` default `"All"`; `selectedOrderType` default `"Dine In"`.
- `TAX_RATE = 0.10`, card/image size constants.

Methods:

| Method | What it does |
| --- | --- |
| `initialize()` | FXML lifecycle hook: fills table list (Table 01–04, selects Table 01), loads menu from DB, updates available count, builds category chips and order-type buttons, attaches search listener, renders products/cart, sets dark-mode icon. |
| `loadMenuFromDb()` | Calls `OrderDAO.getAllMenuItems()`, fills `menuItems` and `menuById`. |
| `toggleTheme()` / `updateThemeIcon()` | Calls `ThemeManager.toggle(root)` and switches moon/sun icon. |
| `createCategoryButtons()` | Collects `"All"` + distinct categories from DB in insertion order; creates chip buttons; clicking updates `selectedCategory`, moves `selected` style class, refreshes products. |
| `createOrderTypeButtons()` | Creates Dine In / Takeaway / Delivery buttons with icons; clicking updates `selectedOrderType` and `type-selected` style. |
| `createProductCard(item)` | Builds one dish card: image/fallback, name, category tag, optional description, price, `−`/qty/`+` stepper. Adds `product-card-selected` (orange border) when quantity > 0. Stepper buttons mutate `cart` then `refreshAfterCartChange()`. |
| `loadFoodImage(item)` | Resolves image via `Utils.getItemImage`; displays `ImageView` clipped with rounded rectangle, else emoji Label. |
| `emojiFor(item)` | Maps category → emoji for fallback. |
| `refreshAfterCartChange()` | `refreshCart()` + `refreshProducts(searchField.getText())`. |
| `refreshProducts(search)` | Clears `productGrid` and re-adds cards filtered by category and case-insensitive name search. |
| `refreshCart()` | Rebuilds cart rows (`name`, `qty × unit price`, line total), computes subtotal, item count, 10% tax, total, updates labels. |
| `handlePayment()` | Validates cart non-empty and customer name present; parses table number digits; builds `OrderItem` list from cart; calls `OrderDAO.placeOrder`; on success sets `orderNumberLabel` to `#id` and calls `openCheckout()`. |
| `parseTableNumber(label)` | Extracts digits from `"Table 03"` → `3`, fallback `1`. |
| `openCheckout(orderId, customer, tableLabel, items)` | Loads `checkout.fxml` with `FXMLLoader`, passes data via `CheckoutController.setOrder(...)`, wires `onBack` and `onPaid` callbacks, applies current theme, swaps scene root. On back: calls `OrderDAO.deleteOrder(orderId)` to cancel the order, resets order label, returns to main root with cart kept. On paid: clears cart/customer, resets order label, refreshes UI, returns to main root. |
| `showAlert(type, title, message)` | Static helper showing a JavaFX `Alert` (`showAndWait()`). |

Calculation used on main screen:
```
subtotal = Σ (item.price × quantity)
tax      = subtotal × 0.10
total    = subtotal + tax
```

---

## 10. Checkout screen (`checkout.fxml` + `CheckoutController`)

### FXML layout (`src/main/resources/application/view/checkout.fxml`)

Root: `BorderPane fx:id="root"` style class `app checkout-root`.

**Top header** (`HBox styleClass="checkout-header"`):
- `Button onAction="#handleBack"` style `back-button` text "Back to Terminal" with `fth-arrow-left` icon.
- `VBox` with title `Payment & Checkout` and dynamic `subtitleLabel` (`Order #id • Table • Type`).
- Spacer `Region`.
- `Label statusBadgeLabel` with style `status-badge`, text `Status: Awaiting Payment`.

**Center** `HBox` with two cards:

1. **Left card** `VBox styleClass="card order-summary-card"`:
   - `Label section-title "Order Summary"`, spacer, `itemCountLabel`.
   - `ScrollPane` style `checkout-items-scroll` containing `VBox summaryItemsBox` (dynamic rows).
   - Discount `TextField discountField` + `Label text="\%"` suffix.
   - Split Bill stepper: `Button −` (`onAction="#decreaseSplit"`), `splitBillLabel`, `Button +` (`onAction="#increaseSplit"`).
   - Tip row: `HBox tipBox` filled dynamically with chips.
   - Totals box `VBox styleClass="checkout-summary-box"`: `subtotalLabel`, `discountAmountLabel`, `taxLabel`, `tipAmountLabel`, separator, `totalDueLabel`.

2. **Right card** `VBox styleClass="card payment-card"`:
   - `Label section-title "Payment Method"`.
   - `HBox paymentMethodBox` — buttons created dynamically.
   - `TextField cashTenderedField` and `Label changeDueLabel`.
   - `HBox quickAmountsBox` — quick buttons created dynamically.
   - Receipt row: `Button onAction="#handlePrintReceipt"` (Print Receipt), `TextField emailField`, `Button onAction="#handleSendEmail"` (send icon).
   - Spacer.
   - `Button onAction="#handleMarkPaid"` orange, wide, with check-circle icon.

FXML note: `text="\%"` is escaped because `%` at the start of a value is interpreted as a resource-bundle key.

### `CheckoutController`

Order data passed from MainController: `orderId`, `customerName`, `tableLabel`, `orderType`, `List<OrderItem> items`.

Checkout state: `subtotal`, `totalDue`, `discountPercent`, `tipPercent`, `splitBill`, `paymentMethod`, `cashTendered`; callbacks `onBack`, `onPaid`; flag `orderReady` prevents listeners from reacting before data is set.

Methods:

| Method | What it does |
| --- | --- |
| `initialize()` | Sets discount field to `0`; attaches listeners for discount (clamped 0–100 → `recalculate()`) and cash tendered (→ `updateChangeDue()`); builds tip buttons and payment-method buttons. |
| `setOrder(...)` | Stores order fields, sets subtitle, resets discount/tip/split/cash values, fills item rows, sets `orderReady=true`, selects `Cash`. |
| `setOnBack(Runnable)` / `setOnPaid(Runnable)` | Callbacks supplied by `MainController` to restore main screen/clear cart. |
| `populateSummaryItems()` | Builds row per order item: name, `qty × $unit`, line total; counts total quantity; sets `itemCountLabel`; computes `subtotal`. |
| `createTipButtons()` | Creates 0/10/15/20% chips; active chip highlighted; clicking sets `tipPercent` and recalculates. |
| `decreaseSplit()` / `increaseSplit()` | Changes `splitBill` (minimum 1) and updates `splitBillLabel`. Split bill is saved as metadata; totals are not divided in this version. |
| `createPaymentMethodButtons()` | Creates Cash / Card / Cash + Card buttons with Feather icons (`fth-dollar-sign`, `fth-credit-card`, `fth-git-branch`). |
| `selectPaymentMethod(method)` | Highlights active button; disables cash field & quick buttons for Card; for Card sets cash tendered = total; recalculates. |
| `createQuickAmountButtons()` | Rebuilds `Exact` + three rounded-up `$10` increments (e.g. total $26.95 → Exact, $30, $40, $50). Clicking calls `setCashTendered`. |
| `setCashTendered(amount)` | Updates state + text field; updates change due. |
| `updateChangeDue()` | For Cash: `max(0, cashTendered − totalDue)`; for Card / Cash + Card: `0`; sets green label. |
| `recalculate()` | Computes `discountAmount`, `taxable`, `tax`, `tipAmount`, `totalDue`; updates all labels; rebuilds quick buttons; keeps Card cash field synced. |
| `handlePrintReceipt()` | Demo information alert (printing not connected). |
| `handleSendEmail()` | Basic `@` validation then demo confirmation alert. |
| `handleBack()` | Runs `onBack` — deletes the order from the DB (cancel) and returns to main screen with cart preserved. |
| `handleMarkPaid()` | Validates cash (Cash must cover total; Cash + Card cash between 0 and total); builds `PaymentDetails` (Card records cash = total); calls `OrderDAO.markOrderPaid`; on success updates badge to `Status: Paid`, shows info alert, runs `onPaid`. |
| `parseDouble`, `clamp`, `showAlert` | Small helpers for parsing safely, bounding values, and showing alerts. |

Checkout formulas:
```
discountAmount = subtotal × discountPercent / 100
taxable        = subtotal − discountAmount
tax            = taxable × 0.10
tipAmount      = subtotal × tipPercent / 100
totalDue       = taxable + tax + tipAmount
changeDue      = max(0, cashTendered − totalDue)   // only for Cash
```

---

## 11. Styling & theming (`application/style/application.css`)

File is organized into 7 commented sections (theme, base, sidebar, main screen, checkout, PIN screen, chef orders).

### 1) Theme colors
All colors are **looked-up color variables** defined on `.root`:

| Variable | Light | Dark | Used for |
| --- | --- | --- | --- |
| `-color-bg` | `#FBF0E6` | `#14100D` | Window/background cream (dark: very dark brown) |
| `-color-card` | `#FFFFFF` | `#221B16` | Panels, cards, product cards |
| `-color-surface` | `#FFF9F4` | `#221B16` | Reserved surface token |
| `-color-text` | `#1F1F1F` | `#F3EDE7` | Primary text |
| `-color-muted` | `#7D6F63` | `#B3A69A` | Secondary text, subtitles |
| `-color-border` | `#E3D5C7` | `#3D3129` | Card/input borders, separators |
| `-color-field` | `#F4ECE4` | `#2E251E` | Pills, chips, secondary buttons |
| `-color-input` | `#F8F3EE` | `#15110E` | Text field backgrounds (darker than cards in dark mode) |
| `-color-chip` | `#F1E9E1` | `#2E251E` | Tags, small chips |
| `-color-summary-bg` | `#F7F0E9` | `#2B221B` | Summary boxes |
| `-color-primary` | `#B85300` | `#F08A3C` | Brand orange: buttons, prices, active states |
| `-color-primary-hover` | `#8B5000` | `#FFA159` | Button hover/pressed |
| `-color-primary-soft` | `#FBE3CF` | `#45301F` | Selected chips/categories, soft highlight |
| `-color-on-primary` | `#FFFFFF` | `#1B1511` | Text/icons on primary background (contrast) |
| `-color-success` | `#1A9C3E` | `#57D681` | Change due, Ready badge |
| `-color-success-soft` | `#E2F3E6` | `#1F3A29` | Ready badge background |
| `-color-danger` / `-color-danger-soft` | `#C0392B` / `#FBEAE7` | `#F08A7A` / `#3F2420` | PIN error text |
| `-color-disabled-bg` / `-color-disabled-text` | `#EFEFEF` / `#B5B5B5` | `#332B25` / `#776B61` | Disabled buttons |

Dark mode simply overrides these variables under `.root.dark` — no component rule is duplicated.

Base:
- `.root` sets `-fx-font-family: "Poppins"; -fx-font-size: 13px;`.
- `.ikonli-font-icon { -fx-font-family: "Feather"; }` is essential: without it the inherited Poppins font replaces the icon font and the glyphs become invisible.

### 2) Base/layout
`.app` background; `.label` text color; typography classes `.page-title`, `.section-title`, `.subtitle`, `.field-label`, `.muted-count`; transparent `.scroll-pane` + thin scrollbar; `.separator`.

### 3) Sidebar
`.sidebar` white rounded card; `.logo` orange rounded square with `fth-coffee`; `.nav-button` 44×44 transparent, hover field, `.active` peach background + orange icon. All sidebar buttons, including the dark-mode toggle, use the same `.nav-button` style.

### 4) Main screen
- `.menu-panel`, `.order-panel` white rounded panels with subtle drop shadow.
- Search: `.search-box`, `.search-field` (transparent inner field), `.search-icon`.
- Categories: `.category-button`, hover, `.selected` (soft orange background + orange bold text).
- Product cards: `.product-card`, `.product-card-selected` (orange border), `.food-image`, `.food-emoji`, `.product-name`, `.product-description`, `.product-category` tag, `.product-price`, `.qty-button` (round), `.quantity-label`.
- Order panel: `.order-number` badge, `.order-input` (pill fields + ComboBox styling + popup list styling), `.order-type` + `.type-selected`, `.cart-item` rows, `.cart-name`, `.cart-sub`, `.cart-total`, `.summary-box` + labels/values/`.total-value`.
- Primary button: `.payment-button` orange, hover, pressed, disabled states.

### 5) Checkout screen
`.checkout-root`, `.back-button`, `.status-badge`, `.card`, `.checkout-item-row/name/sub/total`, `.pill-input` (+ `.discount-input`, `.cash-input`), `.suffix-badge`, `.split-box`, `.step-button`, `.split-value`, `.tip-chip` + `.active`, `.change-value` (green), `.pay-method` + `.active`, `.quick-amount`, `.secondary-button`, `.email-input`, `.icon-button`, `.mark-paid-button` (reuses `.payment-button`).

### 6) PIN entry screen
`.pin-root`, `.pin-card`, `.pin-left`, `.pin-right`, `.pin-logo`, `.pin-terminal-title/sub`, `.pin-section-label`, `.staff-card` (+ hover, `.selected`), `.staff-avatar`, `.staff-avatar-text`, `.staff-name/role`, `.pin-shift`, `.pin-demo`, `.pin-signing`, `.pin-role-badge`, `.pin-display`, `.pin-dot` (+ `.filled`), `.pin-hint`, `.pin-error`, `.keypad-button` (+ `.keypad-action`), `.unlock-button` (orange primary button with lock icon).

### 7) Chef Active Orders screen
`.orders-panel`, `.filter-combo`, `.status-chip` (+ `.selected`), `.empty-state`, `.order-card`, `.order-id`, `.location-chip`, `.order-sub`, `.order-item-name/price`, `.card-separator .line`, `.order-total`, `.order-hint`, `.order-card .status-paid/preparing/ready`.

---

## 12. Chef Active Orders screen & auto-polling (`chef_orders.fxml` + `ChefOrdersController`)

### Why polling exists

The cashier and the chef are two separate running copies of the same app, connected only through the shared MySQL database. When the cashier clicks **Mark Order as Paid**, `OrderDAO.markOrderPaid(...)` sets `is_paid = TRUE`. The chef app is not notified directly, so the chef screen checks the database again every **2 seconds** and redraws itself when something changed. Only paid orders (`WHERE is_paid = TRUE`) are loaded, so unpaid/in-progress cashier orders and cancelled orders never appear on the chef screen.

### Step-by-step: what happens in code

1. **Screen opens (PIN `4321`)**
   `PinController.openScreen("/application/view/chef_orders.fxml", ...)` loads the FXML. JavaFX calls `ChefOrdersController.initialize()`:
   - `loadOrders()` → `OrderDAO.getAllOrdersWithItems()` loads paid orders + items.
   - `setupFilters()` → fills Type and Table dropdowns.
   - `createStatusChips()` → builds All / Paid / Prepared / Ready chips.
   - `refreshOrders()` → builds the order cards.
   - `lastOrdersSignature = buildOrdersSignature()` → stores a fingerprint of the data just drawn.
   - `startPolling()` → creates and starts the timer.
   - `updateThemeIcon()` → moon/sun icon from `ThemeManager`.

2. **Timer creation (`startPolling()`)**
   ```java
   pollTimeline = new Timeline(new KeyFrame(
           Duration.seconds(POLL_INTERVAL_SECONDS),   // 2 seconds
           event -> pollOrders()
   ));
   pollTimeline.setCycleCount(Timeline.INDEFINITE);
   pollTimeline.play();
   ```
   - `Timeline` + `KeyFrame` is JavaFX's built-in animation timer. It calls `pollOrders()` on the JavaFX Application Thread every 2 seconds.
   - A listener on `root.sceneProperty()` stops the timeline when the chef root is removed from the scene (`newScene == null`), so it does not keep querying after the screen is replaced.

3. **Each poll (`pollOrders()`)**
   - `loadOrders()` calls `OrderDAO.getAllOrdersWithItems()` again. That method runs:
     1. `SELECT ... FROM orders WHERE is_paid = TRUE ORDER BY created_at DESC`
     2. `SELECT ... FROM order_items oi JOIN menu_items mi ...`
     then attaches each line to its order in a `HashMap<Integer, Order>`.
   - `buildOrdersSignature()` builds a small text fingerprint: the current minute, plus each order's `id`, `status`, `tableNumber`, customer name, and every item's `menuItem.id x quantity`.
   - If the new fingerprint equals `lastOrdersSignature`, nothing changed → **no UI rebuild** (avoids flicker and keeps scroll position).
   - If it differs (new order, changed status, new item, paid flag, or the minute changed so relative labels like `2m ago` refresh), it saves the new fingerprint and calls:
     - `refreshTableFilterOptions()` — updates Table dropdown values while keeping the selected table if it still exists.
     - `createStatusChips()` — updates `All (N)` count and keeps the selected status filter.
     - `refreshOrders()` — rebuilds the visible order cards; the previous scroll position is restored with `Platform.runLater(...)`.

4. **Cashier → chef latency**
   The cashier marks the order paid (`is_paid = TRUE`). Within at most 2 seconds the chef's next `pollOrders()` sees the paid row, the fingerprint changes, and a new card appears automatically with the **Paid** badge — no refresh button needed.

### Clicking a card → Prepared → Ready

In `createOrderCard(order)`, when status is `PAID` or `PREPARING`:
- The card gets a hand cursor and an `onMouseClicked` handler.
- Clicks inside child buttons are ignored (`isInsideButton(event.getTarget())`).
- Otherwise `advanceOrderStatus(order)` runs:
  - `PAID` → next `PREPARING` (button/hint: "Click to prepare") → `OrderDAO.updateStatus(...)` writes `status = 'PREPARING'`. Badge becomes **Prepared**.
  - `PREPARING` → next `READY` (hint: "Click when ready") → `OrderDAO.updateStatus(...)` writes `status = 'DONE'` (SQL name for Ready). Badge becomes **Ready**.
  - `READY` → no further click handler; hint shows "Ready to serve".
- After each update, `loadOrders()` reloads from MySQL and filters/chips/cards rebuild immediately, without waiting for the 2s poll.
- The next poll sees the same data signature and does not redraw again.

### Notes

- Polling runs on the JavaFX UI thread; with a local MySQL database the two small queries are fast enough for a coursework/demo app. For a large production system, move the DB call to a `Task`/background thread.
- Polling only reloads data; it does not touch the cashier screen or the database (read-only queries).
- Each poll also refreshes the `All (N)` counter and relative times (`just now`, `2m ago`).
- Only paid orders are shown, so the chef filters are **All, Paid, Prepared, Ready** — there are no New, Preparing, or Served filters anymore.
- If the cashier clicks **Back to Terminal**, `MainController`'s `onBack` callback calls `OrderDAO.deleteOrder(orderId)`; the row disappears from `orders` (and its `order_items` via cascade), so the next poll also removes the card from the chef screen.

---

## 13. Fonts and images

- **Fonts:** `resources/application/fonts/Poppins-{Regular,Medium,SemiBold,Bold}.ttf`, downloaded from Google Fonts. Loaded once by `MainApp.loadFonts()` through `Font.loadFont(InputStream, 12)`. CSS then refers to family `"Poppins"`.
- **Dish images:** `resources/application/assets/images/*.jpg` (~22 Moroccan dishes: tajines, couscous, brochettes, salads, drinks, desserts). `Utils.getItemImage` computes filename from the dish name in DB, so DB dish names must match the slugified filenames (e.g. `Tajine Poulet Citron` → `tajine_poulet_citron.jpg`). Missing image → emoji fallback based on category.
- **Icons:** Feather icon font supplied by `ikonli-feather-pack`; only icon literals starting with `fth-` are used. Any `FontIcon` placed inside a `Button` in FXML must be wrapped in `<graphic>`.

---

## 14. End-to-end flow (what happens when a cashier uses the app)

```
App starts
  → MainApp.loadFonts()
  → FXMLLoader loads pin.fxml
  → PinController.initialize()
      → staff card selection + 4 PIN dots + keypad
      → ThemeManager.apply(pinRoot)

User enters PIN and clicks Unlock Terminal
  → 1234: FXMLLoader loads main.fxml (cashier orders terminal)
  → 4321: FXMLLoader loads chef_orders.fxml (chef Active Orders)
      → ChefOrdersController.initialize()
          → OrderDAO.getAllOrdersWithItems() [only is_paid = TRUE]
          → filters (All / Paid / Prepared / Ready), order cards
          → startPolling(): Timeline every 2s calls pollOrders()
              → reloads paid orders, compares fingerprint, rebuilds cards if changed
  → other PIN: red error message, PIN cleared

Cashier screen loaded
  → MainController.initialize()
      → OrderDAO.getAllMenuItems()  [SELECT menu_items]
      → builds category chips, order types, product cards, cart summary

Cashier adds items (+, − on product cards)
  → cart map updated → refreshCart() + refreshProducts()

Cashier enters customer + selects table/order type, clicks Proceed to Payment
  → validation (cart not empty, customer not empty)
  → OrderDAO.placeOrder(...)  [transaction: INSERT orders + order_items]
  → returns new orderId
  → FXMLLoader loads checkout.fxml
  → CheckoutController.setOrder(orderId, customer, tableLabel, orderType, items)
  → scene root switched to checkout; theme applied

Cashier adjusts discount / tip / split / payment method / cash tendered
  → listeners + recalculate() update totals and change due on screen
  (no DB writes yet)

Cashier clicks Mark Order as Paid
  → validation of cash amount
  → OrderDAO.markOrderPaid(orderId, PaymentDetails)
      [UPDATE orders SET is_paid=TRUE, payment_method, ... WHERE id=?]
  → success alert
  → onPaid callback: clear cart/customer, reset order label, switch back to main screen
  → chef polling sees the paid order within 2s → card appears as Paid
  → chef clicks card → status PREPARING (Prepared)
  → chef clicks card again → status DONE (Ready)

Cashier clicks Back to Terminal instead
  → onBack callback: OrderDAO.deleteOrder(orderId)
      [DELETE FROM orders WHERE id=?  → order_items cascade-deleted]
  → orderNumberLabel reset to #New
  → switch scene root back to main screen
  → cart is still in memory unchanged; order is cancelled and removed from DB
  → chef polling no longer sees it (card disappears from chef screen)
```

---

## 15. How to explain the code to a professor (quick talking points)

- **MVC-ish separation:** `model` = data classes; `view` = FXML + CSS; `controller` = JavaFX controllers; `db` = DAO/data access; `util` = cross-cutting helpers.
- **No SQL in UI/controllers** — all SQL is isolated in `OrderDAO` (single responsibility). Prepared statements prevent injection; order creation is transactional.
- **Dynamic UI built from data:** categories come from distinct DB categories; product cards and cart rows are built programmatically; only static shell is in FXML.
- **Theme system:** CSS looked-up colors + root style class toggle + `Preferences` persistence; no duplicated stylesheet for dark mode.
- **Modern Java features:** `record` (`PaymentDetails`), `switch` expressions (`emojiFor`), `var`, lambdas/streams (`refreshProducts`), try-with-resources (`OrderDAO`), text blocks not used.
- **Resources bundled:** Poppins fonts and Feather icon font shipped inside the app; images matched by slug naming with emoji fallback.
- **Modular app:** `module-info.java` controls JavaFX/DB/Preferences access; FXML reflection requires `opens`.
- **Auto-refresh:** the chef screen uses a `Timeline` (2s) that reloads orders from MySQL and compares a fingerprint before rebuilding cards, so new cashier orders appear automatically without a refresh button.

---

## 16. Known limitations / possible oral-defense questions

| Topic | Current behavior / answer |
| --- | --- |
| README outdated | It still describes an in-memory no-database version; current code uses MySQL and the Moroccan menu. |
| Unused dependencies | ControlsFX/FormsFX/ValidatorFX/BootstrapFX and JavaFX web/swing/media are declared for future use only. |
| Unused classes | `Product` is legacy; `getItemsForOrder` is a ready helper not used by a screen. |
| Chef order card click | Only paid orders are shown. Clicking a Paid card changes it to Prepared (`PREPARING`); clicking Prepared changes it to Ready (`DONE`); Ready is final. |
| PIN security | Demo PINs are fixed in `PinController` (`1234` cashier, `4321` chef); staff cards are visual selection only and do not change the routing PIN. |
| Chef auto-polling | The chef screen polls MySQL every 2 seconds on the JavaFX thread and reloads the cards when order data changes; no push/WebSocket is used. |
| Split bill | Stored as a value, but totals are not divided per person on screen. |
| Receipt print/email | Demo alerts only (no printer/SMTP integration). |
| Customer/table | Tables are hardcoded (Table 01–04); customer name required by the current validation. |
| DB credentials | Hardcoded for local coursework (`root` / empty password). |
| Taxes/tips | Tax fixed 10%; tip percent applies to subtotal. |
| Images | Dish name must slug-match filename; otherwise emoji fallback. |
| Schema changes | Existing databases must run `migration_20261227_design.sql` (phpMyAdmin SQL tab or CLI). |
| No tests yet | JUnit dependencies exist; `src/test` not created. |
| Back from checkout | Order header+items were inserted when opening checkout; clicking Back to Terminal deletes that order from DB (cancel) and keeps the cart on screen for editing. Re-proceeding inserts a new order. |
| Status vs paid | Chef only sees paid orders (`is_paid = TRUE`). A paid order with DB status `NEW` shows as Paid; clicking advances it to Prepared (`PREPARING`) then Ready (`DONE`). |

---

## 17. Setup checklist

1. Install JDK 17+ and MySQL (XAMPP/WAMP/MySQL Server).
2. Import/run `initiation_database_20261207.sql` (creates `restaurant_db` + tables + sample items), then `migration_20261227_design.sql` (adds description + payment columns).
3. Adjust DB credentials in `DBConnection.java` if your MySQL differs from `root` with empty password.
4. Open project in IntelliJ/Eclipse as a Maven project; let Maven download dependencies.
5. Run `application.Launcher` (or `mvnw javafx:run`). In Eclipse ensure JavaFX modules from Maven dependencies are on the module path.
6. Optional: add dish descriptions via SQL `UPDATE menu_items SET description = '...' WHERE name = '...';` and add images named after expected slugs in `src/main/resources/application/assets/images/`.
7. Test dark mode with the bottom sidebar button; it should persist across restarts via `java.util.prefs`.
8. On the PIN screen test: `1234` opens the cashier terminal, `4321` opens chef Active Orders, and any other PIN shows the error message.
9. To test auto-polling: open the chef screen in one run (PIN `4321`), open the cashier in another run (PIN `1234`), place an order with **Proceed to Payment** — it appears on the chef screen within about 2 seconds.
