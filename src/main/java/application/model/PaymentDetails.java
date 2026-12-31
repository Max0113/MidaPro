package application.model;

/**
 * Payment information collected on the checkout screen.
 * A record is used because this is just an immutable bundle of values
 * passed from the checkout screen to the database layer.
 */
public record PaymentDetails(
        String paymentMethod,
        double discountPercent,
        int splitBill,
        double tipPercent,
        double cashTendered
) {}
