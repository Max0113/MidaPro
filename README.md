# MidaPro

A desktop Point-of-Sale (POS) application for restaurants, built with JavaFX 21 and Maven.

## The Idea

MidaPro gives restaurant staff one fast, single-screen workspace for taking an order.
Instead of paging through menus and forms, the cashier sees the whole menu on the left,
builds the order on the right, and confirms payment without ever leaving the screen.

The interface is split into three panels:

- **Sidebar** – navigation icons for the different sections of the venue.
- **Menu panel** – the dish catalogue as image cards, filterable by category
  (Chinese, Continental, Italian, Mexican, Seafood) and searchable by name.
  Each card shows the price and an add (`+`) button.
- **Order panel** – the live cart with per-item quantity controls (`+`, `−`, remove),
  plus table selection, customer name, and order type (Dine In / Takeaway / Delivery).
  An order summary keeps item count, subtotal, 10% tax, and total in sync as items change.

Pressing **Proceed to Payment** validates the order and shows a confirmation dialog
with the customer, table, and total.

The project is intentionally self-contained for learning and prototyping: products are
defined in memory in `MainController`, the UI is described in FXML and styled with a
custom dark-theme CSS file, and there is no database or backend yet. Product images are
optional — when an image is missing, the card falls back to the product's emoji.

### Technology

| Layer | Choice |
| --- | --- |
| Language | Java 17 (`release` target) |
| UI toolkit | JavaFX 21.0.6 (controls, FXML, web, swing, media) |
| Build | Maven, via the bundled Maven Wrapper |
| Layout / styling | FXML (`main.fxml`) + CSS (`application.css`) |
| Extras on the classpath | ControlsFX, FormsFX, ValidatorFX, Ikonli, BootstrapFX |

## Setup

### Prerequisites

- **JDK 17 or newer** (JDK 21 is recommended, since the JavaFX 21 runtime expects a
  modern JDK). Verify with `java -version`.
- **Internet access on the first build** so Maven can download dependencies and the
  wrapper's Maven distribution (3.8.5).
- No separate JavaFX SDK is required — JavaFX artifacts are resolved by Maven.

### Build a JAR

```bash
# Windows
.\mvnw.cmd clean package

# macOS / Linux
./mvnw clean package
```

The build output is `target/MidaPro-1.0-SNAPSHOT.jar`. Launch the app with
`javafx:run` (or from the IDE) rather than `java -jar` — the project is a Java module
(`module-info.java`), so JavaFX must be placed on the module path at runtime.
]()

### Run the application

From the project root, use the Maven Wrapper (it downloads Maven automatically if needed):

```bash
# Windows
.\mvnw.cmd javafx:run

# macOS / Linux
./mvnw javafx:run
```

The app opens a 1280×800 window titled **Restaurant POS**. The JavaFX Maven plugin is
configured with `application/application.Launcher` as its main class.


### Open in IntelliJ IDEA

1. **File → Open** and select the project folder (or `pom.xml`); accept the prompt to
   open it as a Maven project and let the import finish.
2. Make sure **File → Project Structure → Project SDK** is set to a JDK 17 or newer,
   and that the Maven runner uses the same JDK.
3. Run either:
   - the `Launcher` class (`application.Launcher`) with a standard *Application* run
     configuration, or
   - the Maven goal `javafx:run`.

The imported module is named `MidaPro`, matching the `artifactId` in `pom.xml`.

### Optional: product images

Dish photos are looked up under `src/main/resources/images/` using the file names
declared in `MainController` (for example `grilled-grouper.jpg`, `fried-rice.jpg`).
Drop your own images there to replace the emoji placeholders; the folder does not exist
until you create it.
