package application.model;

/**
 * Status shown on the chef "Active Orders" screen.
 *
 * The chef screen only shows paid orders (is_paid = TRUE). The database still
 * uses the original status values NEW / PREPARING / DONE, so fromDatabase()
 * translates them into the three kitchen statuses:
 *
 *   not paid                        -> null (hidden from the chef)
 *   paid + status NEW               -> PAID      ("Paid")
 *   paid + status PREPARING         -> PREPARING ("Prepared")
 *   paid + status DONE / READY      -> READY     ("Ready")
 *
 * Clicking a Paid card moves it to Prepared; clicking a Prepared card moves it to Ready.
 */
public enum OrderStatus {
    PAID("Paid"),
    PREPARING("Prepared"),
    READY("Ready");

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static OrderStatus fromDatabase(String dbStatus, boolean isPaid) {
        if (!isPaid) {
            return null;
        }
        if (dbStatus == null) {
            return PAID;
        }
        return switch (dbStatus.toUpperCase()) {
            case "PREPARING" -> PREPARING;
            case "DONE", "READY" -> READY;
            default -> PAID; // paid order whose kitchen status is still NEW
        };
    }
}
