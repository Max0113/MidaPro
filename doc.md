# MidaPro — Full Project Documentation

> A desktop **Restaurant Point-of-Sale (POS)** application built with **JavaFX 21**, **FXML**, **CSS**, and **MySQL**.
> This document explains how the project works today, what is already implemented, what is broken or missing, and which features should be added next (with priorities and acceptance criteria).

---

## Table of Contents

1. [What the app does](#1-what-the-app-does)
2. [Technology stack](#2-technology-stack)
3. [Project structure](#3-project-structure)
4. [Architecture](#4-architecture)
5. [How it works — step by step](#5-how-it-works--step-by-step)
6. [Database layer](#6-database-layer)
7. [UI layer (FXML + CSS)](#7-ui-layer-fxml--css)
8. [Image resolution logic](#8-image-resolution-logic)
9. [Feature inventory (what exists)](#9-feature-inventory-what-exists)
10. [Known bugs, risks and technical debt](#10-known-bugs-risks-and-technical-debt)
11. [Features that must be added (roadmap)](#11-features-that-must-be-added-roadmap)
12. [Suggested target architecture](#12-suggested-target-architecture)
13. [How to run the project](#13-how-to-run-the-project)
14. [Manual test checklist](#14-manual-test-checklist)
15. [Documentation drift (README vs. reality)](#15-documentation-drift-readme-vs-reality)

---

## 1. What the app does

MidaPro is a **single-window cashier workspace** for a restaurant:

- The left sidebar is navigation.
- The middle panel shows the **menu as image cards**, filterable by category and searchable by name.
- The right panel is the **live order (cart)**: table selection, customer name, order type, quantity controls, and a running summary (item count, subtotal, 10% tax, total).
- **Proceed to Payment** validates the order, writes it to MySQL in a single transaction, and shows a confirmation with the generated order number.

The menu is **not hardcoded anymore** — it is loaded from the `menu_items` table at startup. Orders and order lines are persisted to `orders` and `order_items`.

The database schema also anticipates a **kitchen/chef screen** (order status `NEW → PREPARING → DONE`, plus DAO methods for it), but **no kitchen UI exists yet**.

---

## 2. Technology stack

| Layer | Choice | Notes |
| --- | --- | --- |
| Language | Java 17 (`maven.compiler.release = 17`) | Uses `switch` expressions, records, `var` |
| UI toolkit | JavaFX 21.0.6 | `javafx-controls`, `javafx-fxml`, `javafx-web`, `javafx-swing`, `javafx-media` |
| Layout | FXML (`main.fxml`) | Declarative layout, controller binding |
| Styling | CSS (`application.css`) | Custom dark theme, ~360 lines |
| Build | Maven + Maven Wrapper 3.8.5 | `mvnw.cmd` / `mvnw` |
| Database | MySQL 8 (`mysql-connector-j 8.4.0`) | Schema in `migrations/` |
| Extra libraries (declared, mostly unused) | ControlsFX 11.2.1, FormsFX 11.6.0, ValidatorFX 0.6.1, Ikonli 12.3.1, BootstrapFX 0.4.0 | On the module path but not used in code |
| Tests | JUnit 5.12.1 (declared) | **No test sources exist** |
| Module system | JPMS (`module-info.java`) | Module name: `application` |

**Runtime prerequisites**

- JDK 17 or newer (JDK 21 recommended).
- A running MySQL server on `localhost:3306` with database `restaurant_db`.
- First build needs internet access (Maven dependencies + wrapper distribution).

---

## 3. Project structure

```
MidaPro/
├── pom.xml                     # Maven build, dependencies, javafx-maven-plugin
├── mvnw / mvnw.cmd             # Maven Wrapper
├── README.md                   # Short project intro (partially outdated)
├── doc.md                      # This document
├── .mvn/                       # Wrapper config
├── target/                     # Build output (git-ignored)
└── src/main/
    ├── java/
    │   ├── module-info.java
    │   └── application/
    │       ├── Launcher.java            # main() → Application.launch(MainApp)
    │       ├── MainApp.java             # JavaFX Application: loads FXML + CSS, 1280×800
    │       ├── controller/
    │       │   ├── MainController.java  # ALL screen logic (menu, cart, payment)
    │       │   └── Utils.java           # product-name → image file slug
    │       ├── db/
    │       │   ├── DBConnection.java    # hardcoded JDBC URL/user/password
    │       │   ├── OrderDAO.java        # all SQL (menu read, order write, status read/update)
    │       │   └── TestDB.java          # standalone DB smoke test (main method)
    │       ├── migrations/
    │       │   └── initiation_database_20261207.sql   # schema + sample data
    │       └── model/
    │           ├── MenuItem.java        # id, name, price, category, available, imagePath
    │           ├── Order.java           # id, customer, table, status, createdAt
    │           ├── OrderItem.java       # id, orderId, MenuItem, quantity
    │           ├── OrderStatus.java     # enum NEW, PREPARING, DONE
    │           └── Product.java         # UNUSED record (legacy)
    └── resources/
        └── application/
            ├── view/main.fxml           # 3-panel layout
            ├── style/application.css    # dark theme
            └── assets/images/*.jpg      # 22 Moroccan dish photos
```

---

## 4. Architecture

The app uses a simple **MVC-ish, two-layer** design. There is no service layer and no repository abstraction.

```
┌──────────────────────────────────────────────────────────────┐
│                        JavaFX Runtime                        │
│                                                              │
│  Launcher.main()                                             │
│        │                                                     │
│        ▼                                                     │
│  MainApp.start(stage)                                        │
│        │  loads /application/view/main.fxml                  │
│        │  loads /application/style/application.css           │
│        ▼                                                     │
│  MainController (controller)  ◄──── FXML bindings (@FXML)    │
│        │                                                     │
│        │  menu / cart state in memory                        │
│        │                                                     │
│        ├──────────────► Utils.getItemImage(name)             │
│        │                (name → /assets/images/<slug>.jpg)   │
│        │                                                     │
│        └──────────────► OrderDAO (static methods)            │
│                              │                               │
│                              ▼                               │
│                        DBConnection.getConnection()          │
│                              │  JDBC                        │
│                              ▼                               │
│                        MySQL: restaurant_db                  │
│                        menu_items / orders / order_items     │
└──────────────────────────────────────────────────────────────┘
```

**Key architectural facts**

- `OrderDAO` is a **static utility class**; there is no dependency injection.
- Every DAO call opens a **new physical connection** and closes it (try-with-resources). There is no connection pool.
- All SQL lives in `OrderDAO`. `MainController` never writes SQL directly.
- The controller holds **two copies of menu data**: `List<MenuItem> menuItems` (display order) and `Map<Integer, MenuItem> menuById` (fast lookup by id).
- The cart is a `LinkedHashMap<Integer, Integer>` — **menu item id → quantity**. It is intentionally insertion-ordered.
- The controller is the only view controller; there are no secondary windows except native `Alert` dialogs.

---

## 5. How it works — step by step

### 5.1 Application startup

1. `Launcher.main()` calls `Application.launch(MainApp.class, args)`.
2. `MainApp.start()`:
   - Loads `/application/view/main.fxml` with `FXMLLoader`.
   - Creates a `Scene` at **1280×800**.
   - Adds `application.css` to the scene stylesheets (the FXML also references it — applied twice, harmless).
   - Sets title **"Restaurant POS"**, minimum size **1100×700**.
3. JavaFX instantiates `MainController` and calls its `@FXML initialize()` **on the JavaFX Application Thread**:
   - Fills `tableCombo` with hardcoded `Table 01 … Table 04`, selects `Table 01`.
   - Calls `loadMenuFromDb()` → `OrderDAO.getAllMenuItems()`.
   - `createCategories()` → builds category buttons **from the loaded menu data** (plus `"All"`).
   - `createOrderTypes()` → builds `DINE IN`, `TAKEAWAY`, `DELIVERY`.
   - Registers a listener on `searchField.textProperty()`.
   - `refreshProducts("")` and `refreshCart()`.

> ⚠️ **The DB call happens on the UI thread.** If MySQL is down or slow, the window can freeze or fail to appear. There is no timeout in the JDBC URL.

### 5.2 Menu loading

`OrderDAO.getAllMenuItems()` runs:

```sql
SELECT id, name, price, category, is_available, image_path
FROM menu_items
WHERE is_available = TRUE
ORDER BY category, name;
```

Each row becomes a `MenuItem`. **If the query throws, the exception is printed to the console and an empty list is returned** — the user just sees an empty menu with no error message.

### 5.3 Browsing and filtering

- **Category filter:** `selectedCategory` starts as `"All"`. Category buttons are generated in `LinkedHashSet` order, so `All` is first, then categories in the order they appear in the DB result (alphabetical by category because of `ORDER BY category`).
- **Search:** a listener calls `refreshProducts(newValue)`. Matching is `name.toLowerCase().contains(search.toLowerCase().trim())`.
- **Combined:** a product is shown only if it matches **both** the selected category and the search text.
- `refreshProducts()` **clears and rebuilds every card** on every keystroke, category change, and cart change. This is simple but not efficient for large menus.

### 5.4 Product card

`createProductCard(MenuItem)` builds a `VBox` programmatically (not in FXML):

- Image container (`StackPane`, class `food-image`, height 145):
  - Tries `Utils.getItemImage(item.getName())` → `/application/assets/images/<slug>.jpg`.
  - If the resource is missing or loading throws, falls back to an **emoji chosen by category** (`emojiFor`).
- Name label (wraps text).
- Footer: price (`$%.2f`), spacer, current quantity, `+` button.

Clicking `+` does `cart.merge(id, 1, Integer::sum)`, then refreshes **both** the cart and the product grid (so the quantity badge updates).

> The card uses `Utils` and **ignores** `MenuItem.getImagePath()` even though the DB has an `image_path` column. See [§10](#10-known-bugs-risks-and-technical-debt).

### 5.5 Cart behaviour

`refreshCart()` rebuilds the cart list from scratch:

- Iterates the `cart` map in insertion order.
- For each entry, looks up the `MenuItem` in `menuById`, computes line subtotal and total item count.
- Creates a row: name, `"$price x qty"`, `−`, quantity, `+`, `×`.
- `−` decrements; at quantity 1 it **removes the line** (no undo).
- `×` removes the line immediately.
- After the loop: `tax = subtotal * 0.10`, `total = subtotal + tax`, and the four summary labels are updated.

**Tax rate** is a constant: `private static final double TAX_RATE = 0.10;`.

### 5.6 Payment

`handlePayment()` (bound via `onAction="#handlePayment"`):

1. **Validation**
   - Empty cart → warning alert, stop.
   - Empty customer name → warning alert, stop.
2. **Table parsing:** `"Table 03"` → strips non-digits → `3`. On any failure it silently defaults to `1`.
3. **Build order lines:** for each cart entry, `new OrderItem(0, 0, menuItem, quantity)` (ids are placeholders; the DB generates them).
4. **Persist:** `OrderDAO.placeOrder(customer, tableNumber, items)`:
   - Opens a connection, `setAutoCommit(false)`.
   - Inserts into `orders (customer_name, table_number, status) VALUES (?, ?, 'NEW')` and reads the generated key.
   - Batch-inserts every line into `order_items`.
   - Commits and returns the order id; on `SQLException` prints the stack trace and returns `-1`.
5. **Result**
   - Success → information alert: `Order #<id> sent to kitchen`, customer, table, total.
   - Then the cart and customer name are cleared and the UI refreshes.
   - Failure → warning alert: "Could not place order. Check console."

> **The order type (DINE IN / TAKEAWAY / DELIVERY) is purely cosmetic.** It is never read and never saved. The schema has no `order_type` column.

> **Totals are not stored.** The DB knows quantities and unit prices, but not the tax or final total that the cashier saw. Recomputing later can produce a different number if prices change.

### 5.7 Order status flow (designed, not wired)

`OrderStatus` defines `NEW → PREPARING → DONE`, and `OrderDAO` already provides:

- `getOrdersByStatus(OrderStatus)` — orders for the kitchen board.
- `getItemsForOrder(int orderId)` — order lines with joined menu data.
- `updateStatus(int orderId, OrderStatus)` — chef moves an order forward.

**Nothing calls these three methods.** There is no kitchen screen, no polling, no status button.

---

## 6. Database layer

### 6.1 Connection

`DBConnection` holds **hardcoded** credentials:

```java
URL  = "jdbc:mysql://localhost:3306/restaurant_db?useSSL=false&serverTimezone=UTC"
USER = "root"
PASS = "mysql123"   // uncommitted local change (was "")
```

`getConnection()` simply calls `DriverManager.getConnection(...)`.

### 6.2 Schema (`initiation_database_20261207.sql`)

```
restaurant_db
├── menu_items
│   ├── id            INT PK AUTO_INCREMENT
│   ├── name          VARCHAR(100) NOT NULL
│   ├── price         DECIMAL(8,2) NOT NULL
│   ├── category      VARCHAR(50)
│   ├── is_available  BOOLEAN DEFAULT TRUE
│   └── image_path    VARCHAR(255)          -- stored but unused by the UI
│
├── orders
│   ├── id            INT PK AUTO_INCREMENT
│   ├── customer_name VARCHAR(100) NOT NULL
│   ├── table_number  INT NOT NULL
│   ├── status        ENUM('NEW','PREPARING','DONE') DEFAULT 'NEW'
│   └── created_at    DATETIME DEFAULT CURRENT_TIMESTAMP
│
└── order_items
    ├── id            INT PK AUTO_INCREMENT
    ├── order_id      INT NOT NULL  → orders(id) ON DELETE CASCADE
    ├── menu_item_id  INT NOT NULL  → menu_items(id)
    └── quantity      INT NOT NULL DEFAULT 1
```

**Relationship:** one `orders` row → many `order_items` rows → each references one `menu_items` row.

The SQL file also seeds six demo rows: `Pizza Margherita`, `Pizza Pepperoni`, `Burger Classic`, `Caesar Salad`, `Coca Cola`, `Water`. These categories (`Pizza`, `Burger`, `Salad`, `Drink`) **do not match** the 22 Moroccan images or the emoji switch (`Tajine`, `Couscous`, `Grillade`, `Boisson`, `Dessert`, `Salade`, `Entrée`). The developer evidently populated the DB separately with Moroccan dishes. See [§10](#10-known-bugs-risks-and-technical-debt).

### 6.3 DAO methods

| Method | SQL operation | Used by |
| --- | --- | --- |
| `getAllMenuItems()` | `SELECT … FROM menu_items WHERE is_available = TRUE` | `MainController.initialize()` |
| `placeOrder(customer, table, items)` | Transaction: `INSERT orders` + batch `INSERT order_items` | `handlePayment()` |
| `getOrdersByStatus(status)` | `SELECT … FROM orders WHERE status = ? ORDER BY created_at ASC` | **unused** |
| `getItemsForOrder(orderId)` | `SELECT … JOIN menu_items … WHERE order_id = ?` | **unused** |
| `updateStatus(orderId, status)` | `UPDATE orders SET status = ? WHERE id = ?` | **unused** |

There is **no** menu CRUD (create/update/delete), no price-change DAO, no table DAO, no user DAO, no reporting query.

---

## 7. UI layer (FXML + CSS)

### 7.1 Layout — `main.fxml`

Root is a `BorderPane` with `styleClass="app"` and controller `application.controller.MainController`.

```
HBox (padding 16, spacing 20)
├── VBox sidebar (90 wide)            styleClass="sidebar"
│   ├── Label "🍽"                     styleClass="logo"
│   └── 7 nav Buttons "☰ 🍴 🌱 🍕 🍸 🥚 🍦"  (only "🍴" is .active)
│
├── VBox menu-panel (grows)           styleClass="menu-panel"
│   ├── HBox header: Label "Main Course Menu" + Region + TextField searchField
│   ├── HBox categoriesBox            (filled at runtime)
│   └── ScrollPane product-scroll
│       └── FlowPane productGrid      (filled at runtime)
│
└── VBox order-panel (390 wide)       styleClass="order-panel"
    ├── Label "Order Details"
    ├── ComboBox tableCombo
    ├── TextField customerField
    ├── HBox orderTypes               (filled at runtime)
    ├── Separator
    ├── ScrollPane cart-scroll → VBox cartItems
    ├── VBox summary-box
    │   ├── Item(s)    → itemCountLabel
    │   ├── Subtotal   → subtotalLabel
    │   ├── Tax (10%)  → taxLabel
    │   ├── Separator
    │   └── Total      → totalLabel
    └── Button "🛒 Proceed to Payment"  onAction="#handlePayment"
```

### 7.2 CSS design tokens

The theme is a **dark slate-blue** palette with green and gold accents:

| Token | Value | Used for |
| --- | --- | --- |
| App background | `#252d3a` | `.root`, `.app` |
| Panel background | `#303e50` | sidebar, menu, order panels |
| Panel border | `#435064` | panels |
| Input background | `#3b4a5d` / `#3c4a5d` | inputs, cart cards, summary |
| Accent green | `#64b53e` / `#65bd42` | prices, selected order type, payment |
| Accent gold | `#d5a12f` | selected category |
| Accent blue | `#4088ae` | active nav icon |
| Danger red | `#e66a6a` | remove button |
| Text primary | `#ffffff` | titles and values |
| Text muted | `#bdc7d4` / `#aab5c4` | labels, placeholders |
| Corner radius | 7–25 px | cards and panels |

All styling classes (`product-card`, `cart-card`, `summary-box`, `payment-button`, …) are applied programmatically where the nodes are generated at runtime.

---

## 8. Image resolution logic

`Utils.getItemImage(String name)` converts a dish name into a resource path:

1. Lowercase the name.
2. Replace accented characters (`é è ê à â ô î ï û ü ç æ œ`) with ASCII equivalents.
3. Remove apostrophes.
4. Replace every run of non-alphanumeric characters with `_`.
5. Return `"/application/assets/images/" + slug + ".jpg"`.

Examples:

| Menu name | Resulting file |
| --- | --- |
| `Tajine Poulet Citron` | `tajine_poulet_citron.jpg` |
| `Couscous Sept Légumes` | `couscous_sept_legumes.jpg` |
| `Thé à la menthe` | `the_a_la_menthe.jpg` |
| `Cornes de gazelle` | `cornes_de_gazelle.jpg` (file is `Cornes_de_gazelle.jpg`) |

The controller then does `getClass().getResource(path)`. If the resource is `null`, it falls back to the category emoji.

**Notes**

- The `.jpg` extension is **hardcoded**. PNG/WebP images will never load.
- Matching is exact after slugging; a typo in a filename silently degrades to an emoji.
- Windows is case-insensitive, but on Linux/macOS `Cornes_de_gazelle.jpg` will **not** match `cornes_de_gazelle.jpg`. Rename files to all-lowercase for portability.
- `MenuItem.imagePath` from the DB is ignored entirely.

---

## 9. Feature inventory (what exists)

### Implemented ✅

| # | Feature | Where |
| --- | --- | --- |
| 1 | Desktop window, 1280×800, min 1100×700 | `MainApp` |
| 2 | Dark-theme 3-panel layout | `main.fxml`, `application.css` |
| 3 | Menu loaded from MySQL at startup | `OrderDAO.getAllMenuItems` |
| 4 | Availability filter (`is_available = TRUE`) | SQL query |
| 5 | Dynamic category buttons built from DB data | `createCategories` |
| 6 | Live search by product name | `searchField` listener |
| 7 | Product cards with image + emoji fallback | `createProductCard` |
| 8 | Add to cart / increment from card | `+` button |
| 9 | Cart with `+`, `−`, remove | `refreshCart` |
| 10 | Running item count, subtotal, 10% tax, total | `refreshCart` |
| 11 | Table selector (4 hardcoded tables) | `tableCombo` |
| 12 | Customer name field | `customerField` |
| 13 | Order type selector (cosmetic only) | `createOrderTypes` |
| 14 | Payment validation (non-empty cart + name) | `handlePayment` |
| 15 | Transactional order insert with generated order id | `OrderDAO.placeOrder` |
| 16 | Success/error dialogs | `handlePayment`, `showAlert` |
| 17 | Cart reset after successful order | `handlePayment` |
| 18 | Standalone DB connection smoke test | `TestDB.main` |
| 19 | Sample schema and seed SQL | `migrations/*.sql` |
| 20 | 22 dish photos with accent-safe slug lookup | `assets/images`, `Utils` |

### Present in code but not wired ⚠️

| Item | Status |
| --- | --- |
| `OrderStatus` enum + status DAO methods | No UI calls them |
| `Product` record | Unused legacy class |
| ControlsFX / FormsFX / ValidatorFX / Ikonli / BootstrapFX | Declared dependencies, never imported |
| `javafx-web`, `javafx-swing`, `javafx-media` | Declared, never used |
| `menu_items.image_path` | Column exists, UI ignores it |
| JUnit 5 | Dependencies declared, no `src/test` |

---

## 10. Known bugs, risks and technical debt

Ordered roughly by impact.

### Critical / security

1. **Hardcoded DB credentials in source control.**
   `DBConnection.java` contains `root` / `mysql123`. Anyone with repo access has DB access. Passwords must move to environment variables or a config file excluded from git.
2. **No authentication or authorization.**
   Anyone who opens the app can place orders. There is no cashier/admin role separation.
3. **No audit trail.**
   Orders can be inserted with no record of *who* created them, and no record of edits.

### Correctness

4. **Order type is never saved.** `DINE IN` / `TAKEAWAY` / `DELIVERY` selection is lost on payment; schema lacks `order_type`.
5. **Tax and total are never stored.** Only unit prices and quantities are persisted. Historical receipts cannot be reproduced if prices change.
6. **`double` is used for money.** `MenuItem.price` is `double` while the DB uses `DECIMAL(8,2)`; repeated arithmetic can produce rounding drift. Use `BigDecimal` (or integer cents) end-to-end.
7. **Currency is hardcoded to `$`** in `String.format("$%.2f", …)` and in the summary. No locale/currency configuration.
8. **Silent table-number fallback.** If parsing fails, the order is silently assigned to table 1.
9. **Tables are hardcoded** to `Table 01 … Table 04`; no table table in the DB, no occupancy state, no ability to add/remove tables.
10. **No idempotency / duplicate guard.** Double-clicking payment (before the alert appears) can create two orders.
11. **DB errors are swallowed.** `getAllMenuItems` returns an empty list on failure; the UI shows an empty menu with no explanation. `placeOrder` returns `-1` and only prints a stack trace.
12. **DB access on the JavaFX thread.** Startup and payment can freeze the UI; no JDBC `connectTimeout`/`socketTimeout`, so a dead server can hang the app.
13. **Categories are computed once at startup.** If the menu changes in the DB, the category bar is stale until restart.
14. **`image_path` ignored, `.jpg` hardcoded.** Files must be named exactly as `Utils` derives from the display name; PNG/WebP and case-sensitive filesystems break.
15. **Seed data mismatch.** The SQL seeds Pizza/Burger/Salad/Drink while the images and emoji mapping are Moroccan (Tajine/Couscous/…). A fresh install will show emojis for every card.
16. **No receipt / order history screen.** Once the alert is dismissed, the order can only be found in MySQL.

### Robustness / maintainability

17. **No connection pooling.** Every DAO call opens and closes a TCP connection. Fine for a demo, slow under real use. Consider HikariCP.
18. **`OrderDAO` is a static god-class** with no interface, making unit testing and mocking hard.
19. **All UI logic in one 391-line controller.** Menu rendering, cart math, validation, and persistence are interleaved.
20. **Full grid rebuild on every interaction.** Adding one item re-creates every product card; with hundreds of items this will stutter.
21. **No structured logging.** `e.printStackTrace()` only.
22. **No migrations tool.** Schema changes are manual SQL files with date-based names; no Flyway/Liquibase, no version tracking.
23. **No tests and no CI.** JUnit is declared but `src/test` does not exist.
24. **Dead code and unused dependencies.** `Product`, `TestDB`, and five UI libraries.
25. **Unused `module-info` requirements?** Conversely, `javafx.swing`/`media` are required by `pom.xml` but not by `module-info`; module and classpath are not fully aligned.
26. **Accessibility gaps.** Emoji-only nav buttons have no tooltips or accessible text; no keyboard shortcuts; no focus styling beyond inputs.
27. **No internationalization.** All strings are hardcoded English; prices use `$`.
28. **No packaging.** Only `javafx:run`; no `jpackage` installer or `jlink` runtime image.

---

## 11. Features that must be added (roadmap)

The list below is ordered so that each phase is shippable on its own. Items marked **P0** are prerequisites for any real use.

### Phase 0 — Fix the foundations (P0)

| # | Feature | Why | Acceptance criteria |
| --- | --- | --- | --- |
| 0.1 | **Externalize DB configuration** | Remove secrets from git | `DB_URL`, `DB_USER`, `DB_PASSWORD` read from environment or `config.properties` (git-ignored); app fails with a clear message if missing |
| 0.2 | **Persist order type** | Currently lost | `orders.order_type ENUM('DINE_IN','TAKEAWAY','DELIVERY')`; selected button value passed to `placeOrder`; shown in the confirmation |
| 0.3 | **Persist money snapshot** | Receipts must be reproducible | `order_items.unit_price DECIMAL(8,2)`, `orders.subtotal/tax/total DECIMAL(10,2)`; written at payment time |
| 0.4 | **Use `BigDecimal` for money** | Avoid rounding bugs | All price math uses `BigDecimal` with `RoundingMode.HALF_UP`; DB values mapped with `getBigDecimal` |
| 0.5 | **Centralize configuration** | Tax/currency hardcoded | `app.tax.rate`, `app.currency.symbol`, `app.currency.locale` in one config class |
| 0.6 | **Error handling + user feedback** | Silent failures | DAO throws a checked/unchecked `DataAccessException`; UI shows a dialog with a retry hint; no empty menu without explanation |
| 0.7 | **DB health check at startup** | Better UX | If the connection fails, show a blocking error screen with "Retry" instead of an empty menu |
| 0.8 | **Fix seed data / image naming** | Fresh install looks broken | SQL seeds the actual Moroccan menu; image filenames are lowercase and match `Utils` output; verify every `menu_items.name` resolves to a file |
| 0.9 | **Duplicate-submit guard** | Avoid double orders | Payment button disabled while the insert is in flight; re-enabled after the result |
| 0.10 | **Money-safe table parsing** | No silent table 1 | Table value comes from a real table list; invalid selection blocks payment |

### Phase 1 — Complete the cashier flow (P1)

| # | Feature | Description |
| --- | --- | --- |
| 1.1 | **Order type rules** | Dine-in requires a table; takeaway/delivery require a customer phone/address; disable the table selector for non-dine-in |
| 1.2 | **Discounts** | Percentage or fixed discount per order, shown in the summary and stored in `orders.discount` |
| 1.3 | **Payment method** | Cash / Card / Mobile; cash-tendered and change-due fields; stored in `orders.payment_method` |
| 1.4 | **Hold / resume order** | Park a cart (e.g. "Table 5 waiting") and resume it later; needs a `HOLD` status or a draft-orders table |
| 1.5 | **Order history** | List past orders with date filter, search by customer/table, reopen a read-only detail view |
| 1.6 | **Receipt preview + print** | Printable receipt (JavaFX print or PDF) with order number, items, tax, total, timestamp |
| 1.7 | **Item notes / modifiers** | "No onions", "extra spicy", size options; store as `order_item_notes` or a modifiers table |
| 1.8 | **Table management** | CRUD tables, capacity, occupied/free indicator, merge/split tables |
| 1.9 | **Cart persistence** | Survive an accidental app restart (local file or DB draft) |
| 1.10 | **Keyboard-first workflow** | Shortcuts for search (`Ctrl+F`), add, payment (`F2`), clear cart (`Esc`); barcode/scanner-friendly search |

### Phase 2 — Kitchen and back office (P1/P2)

| # | Feature | Description |
| --- | --- | --- |
| 2.1 | **Kitchen Display System (KDS)** | New screen/tab that polls `getOrdersByStatus(NEW)` every few seconds and shows order cards with items and elapsed time |
| 2.2 | **Status transitions** | `NEW → PREPARING → DONE` buttons calling `updateStatus`; guard invalid transitions; timestamp each transition (`preparing_at`, `done_at`) |
| 2.3 | **Real-time updates** | Replace polling with WebSocket/SSE or at least a 2–3 s poll with visual "new order" sound |
| 2.4 | **Menu management (admin)** | CRUD menu items, price changes, availability toggle, image upload; the cashier screen should reflect changes without restart |
| 2.5 | **Category management** | Categories as a table rather than free-text strings; ordering and visibility |
| 2.6 | **Stock / availability** | Mark items out of stock; auto-disable when stock reaches zero (needs an inventory model) |
| 2.7 | **Users and roles** | Login; roles `CASHIER`, `CHEF`, `MANAGER`; manager-only price/menu edits and reports |
| 2.8 | **Sales reports** | Daily/period totals, top items, revenue by category, tax collected; export CSV/PDF |
| 2.9 | **Shift / cash drawer** | Open/close shift, opening float, expected vs. counted cash, Z-report |
| 2.10 | **Refunds / voids** | Void an order before preparation; refund after payment; audit who did it and why |

### Phase 3 — Production hardening (P2)

| # | Feature | Description |
| --- | --- | --- |
| 3.1 | **Connection pool** | HikariCP; configure pool size and timeouts |
| 3.2 | **Service layer + interfaces** | `MenuService`, `OrderService`, `PaymentService`; DAOs behind interfaces for testability |
| 3.3 | **Unit + integration tests** | JUnit 5 for cart math, tax rounding, status transitions; Testcontainers or H2/MySQL for DAO tests |
| 3.4 | **CI pipeline** | GitHub Actions: build, test, static analysis (Checkstyle/SpotBugs) on every PR |
| 3.5 | **Structured logging** | SLF4J + Logback, log file rotation, no `printStackTrace` |
| 3.6 | **DB migrations** | Flyway or Liquibase with versioned migrations; no manual SQL |
| 3.7 | **Async UI work** | `Task`/`CompletableFuture` for DB calls; never block the JavaFX thread |
| 3.8 | **Packaging** | `jpackage` installer for Windows (and optionally macOS/Linux) with a bundled runtime |
| 3.9 | **Backups** | Scheduled `mysqldump` or a documented backup/restore procedure |
| 3.10 | **Accessibility & i18n** | Tooltips/labels on icon buttons, keyboard navigation, resource bundles for English/French/Arabic, configurable currency and RTL support |

### Phase 4 — Differentiators (P3)

- Customer loyalty points and phone-number lookup.
- Reservation and waitlist management.
- Delivery integration (driver assignment, status tracking).
- Multi-branch support (`branch_id` on orders/menu).
- Offline-first mode with a local SQLite cache and sync.
- Dashboard with charts (JavaFX charts or an embedded web view).
- QR-code menu / self-order kiosk.
- Hardware integration: thermal printer, cash drawer, card terminal.

---

## 12. Suggested target architecture

If the project grows beyond a demo, move to this shape:

```
application/
├── Launcher.java
├── MainApp.java
├── config/
│   └── AppConfig.java            # env vars, tax rate, currency
├── ui/
│   ├── CashierView.fxml / CashierController.java
│   ├── KitchenView.fxml / KitchenController.java
│   ├── HistoryView.fxml / HistoryController.java
│   └── components/               # ProductCard, CartRow, Toast
├── service/
│   ├── MenuService.java
│   ├── OrderService.java
│   └── PaymentService.java
├── repository/
│   ├── MenuRepository.java       # interface
│   ├── OrderRepository.java      # interface
│   └── jdbc/                     # JDBC implementations
├── model/
│   ├── MenuItem, Order, OrderItem, OrderStatus, OrderType
│   └── Money.java                # BigDecimal wrapper
└── db/
    ├── DataSourceProvider.java   # HikariCP
    └── DataAccessException.java
```

**Rules of thumb**

- Controllers only handle UI events and call services.
- Services own business rules (tax, totals, status transitions).
- Repositories own SQL and return domain objects.
- Money is `BigDecimal`; never `double`.
- Every DB call runs off the JavaFX thread.
- Every failure surfaces to the user *and* is logged.

---

## 13. How to run the project

### 1. Prepare MySQL

```sql
-- In MySQL Workbench / CLI:
SOURCE src/main/java/application/migrations/initiation_database_20261207.sql;
```

Or copy-paste the file contents. Then confirm the data:

```sql
USE restaurant_db;
SELECT * FROM menu_items;
```

### 2. Configure credentials

Edit `src/main/java/application/db/DBConnection.java` so `URL`, `USER`, and `PASS` match your local MySQL. (Until Phase 0.1 is done, this is the only place.)

### 3. Verify the connection (optional)

Run `application.db.TestDB` from the IDE. Expected output:

```
✅ Connected to database!
--- menu_items ---
ID=1 | Pizza Margherita     | 8.50
...
```

### 4. Launch

```bash
# Windows
.\mvnw.cmd javafx:run

# macOS / Linux
./mvnw javafx:run
```

> Do **not** use `java -jar` — the project is a JPMS module, so JavaFX must be on the module path (the `javafx-maven-plugin` handles that).

### 5. Build only

```bash
.\mvnw.cmd clean package
# output: target/MidaPro-1.0-SNAPSHOT.jar
```

### 6. Run from IntelliJ IDEA

1. **File → Open** → select `pom.xml`, accept "Open as Project".
2. Set **Project SDK** to JDK 17+ and the Maven runner to the same JDK.
3. Run either `application.Launcher` or the Maven goal `javafx:run`.

---

## 14. Manual test checklist

Use this after any change:

| # | Test | Expected |
| --- | --- | --- |
| 1 | Start with MySQL stopped | Clear error (after Phase 0.6/0.7); today: empty menu |
| 2 | Start with DB up | Menu cards appear with images or emojis |
| 3 | Type in search | Grid filters live, case-insensitive |
| 4 | Click a category | Only that category shows; `All` restores everything |
| 5 | Search + category combined | Both filters apply |
| 6 | Click `+` on a card | Card quantity badge increments; cart row appears |
| 7 | Click `+`/`−` in cart | Quantity and all four summary values update |
| 8 | Click `−` at quantity 1 | Line is removed |
| 9 | Click `×` | Line is removed |
| 10 | Remove all items | Count 0, subtotal/tax/total `$0.00` |
| 11 | Payment with empty cart | Warning "Empty Cart" |
| 12 | Payment with empty name | Warning "Missing Customer" |
| 13 | Valid payment | Alert with order id; cart and name cleared |
| 14 | Check MySQL | One `orders` row + matching `order_items` rows |
| 15 | Switch order type | Selection highlight changes (and, after Phase 0.2, is persisted) |
| 16 | Restart app | Menu reloads; previous order remains in DB |
| 17 | Resize window below 1100×700 | Window refuses to shrink further |
| 18 | Menu item with no image | Emoji fallback for its category |

---

## 15. Documentation drift (README vs. reality)

The existing `README.md` was written before the database was added and is now inaccurate in several places. This document supersedes it for technical detail.

| README claim | Reality |
| --- | --- |
| "products are defined in memory in `MainController`" | Products are loaded from MySQL (`menu_items`) |
| "no database or backend yet" | MySQL + `OrderDAO` are wired in |
| Categories "Chinese, Continental, Italian, Mexican, Seafood" | Categories are whatever the DB contains (currently Moroccan: Tajine, Couscous, Grillade, Boisson, Dessert, Salade, Entrée) |
| Images under `src/main/resources/images/` | Actual path is `src/main/resources/application/assets/images/` |
| `module-info.java` mentioned | Still true, but the module also `requires java.sql` |
| Java 17 / JavaFX 21 | Correct |

**Recommendation:** after Phase 0, update `README.md` to link to this file and keep a single source of truth.

---

## Summary

MidaPro already has a solid, good-looking cashier prototype: a DB-driven menu, a working cart with tax math, and transactional order persistence. What it lacks is everything that turns a prototype into a usable POS — **configuration security, persisted order metadata (type, totals, payment method), a kitchen screen that uses the already-written status DAO, order history, menu administration, and tests**.

Start with **Phase 0** (security + data correctness), then **Phase 1** (complete the cashier flow), then **Phase 2** (kitchen/back office). Each phase is independently shippable.
