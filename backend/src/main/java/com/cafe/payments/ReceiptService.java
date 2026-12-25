package com.cafe.payments;

import com.cafe.common.ApiException;
import com.cafe.orders.Order;
import com.cafe.orders.OrderItem;
import com.cafe.orders.OrderRepository;
import com.cafe.system.AppSettings;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/** Ticket texte 42 colonnes, prêt pour une imprimante thermique 80 mm. */
@Service
@RequiredArgsConstructor
public class ReceiptService {
    private static final int WIDTH = 42;

    private final OrderRepository orders;
    private final PaymentRepository payments;
    private final Clock clock;
    private final AppSettings settings;

    @Value("${cafe.currency}")
    private String currency;

    @Transactional(readOnly = true)
    public String receipt(UUID orderId) {
        Order order = orders.findById(orderId).orElseThrow(() -> ApiException.notFound("Commande"));
        String rule = "-".repeat(WIDTH) + "\n";
        StringBuilder out = new StringBuilder();
        for (String header : new String[]{settings.get("name", "Dos Olivos"), settings.get("address", ""),
                settings.get("phone", "")}) {
            centered(out, header);
        }
        out.append("Commande #").append(order.getOrderNumber()).append("  ")
                .append(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(clock.getZone())
                        .format(order.getCreatedAt())).append('\n').append(rule);
        for (OrderItem item : order.getItems()) {
            line(out, item.getQuantity() + " x " + item.getProductName(), item.getSubtotal());
            if (item.getSupplements() != null) {
                out.append("    + ").append(item.getSupplements()).append('\n');
            }
        }
        out.append(rule);
        if (order.getDiscountAmount().signum() > 0) {
            line(out, "Remise", order.getDiscountAmount().negate());
        }
        line(out, "TOTAL " + currency, order.getTotalAmount());
        for (Payment p : payments.findByOrderIdOrderByPaidAt(orderId)) {
            if (!p.isCancelled()) {
                line(out, "Payé " + p.getPaymentMethod(), p.getAmount());
            }
        }
        if (order.remaining().signum() > 0) {
            line(out, "Reste à payer", order.remaining());
        }
        out.append(rule);
        out.append(settings.get("footer", "Merci de votre visite")).append('\n');
        return out.toString();
    }

    /** Une ligne trop longue pour le papier est coupée en plusieurs. */
    private static void centered(StringBuilder out, String text) {
        for (int i = 0; i < text.length(); i += WIDTH) {
            String part = text.substring(i, Math.min(i + WIDTH, text.length()));
            out.append(" ".repeat((WIDTH - part.length()) / 2)).append(part).append('\n');
        }
    }

    private static void line(StringBuilder out, String label, BigDecimal amount) {
        String value = amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
        int room = WIDTH - value.length() - 1;
        String left = label.length() > room ? label.substring(0, room) : label;
        out.append(left).append(" ".repeat(WIDTH - left.length() - value.length())).append(value).append('\n');
    }
}
