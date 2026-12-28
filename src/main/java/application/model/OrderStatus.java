package application.model;

/**
 * Order status shown on the chef "Active Orders" screen.
 *
 * The database stores NEW, PREPARING or DONE plus an is_paid flag, so
 * fromDatabase() translates those values into the statuses shown in the UI:
 *   NEW        -> New
 *   PREPARING  -> Preparing
 *   DONE       -> Ready
 *   is_paid    -> Paid
 * SERVED is already supported for when the order flow is extended.
 */
public enum OrderStatus {
    NEW("New"),
    PREPARING("Preparing"),
    READY("Ready"),
    SERVED("Served"),
    PAID("Paid");

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static OrderStatus fromDatabase(String dbStatus, boolean isPaid) {
        if (isPaid) {
            return PAID;
        }
        if (dbStatus == null) {
            return NEW;
        }
        return switch (dbStatus.toUpperCase()) {
            case "PREPARING" -> PREPARING;
            case "DONE", "READY" -> READY;
            case "SERVED" -> SERVED;
            case "PAID" -> PAID;
            default -> NEW;
        };
    }
}
