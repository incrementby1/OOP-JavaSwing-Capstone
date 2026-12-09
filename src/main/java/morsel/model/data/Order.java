package morsel.model.data;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class Order {
    public enum Status {
        SENT,
        PREPARING,
        DRIVER_ASSIGNMENT,
        DELIVERY,
        DELIVERED,
        RECEIVED,
        CANCELLED
    }

    public static class LineItem {
        public long itemId;
        public String name;
        public double unitPrice;
        public int quantity;

        public LineItem() {}

        public LineItem(long itemId, String name, double unitPrice, int quantity) {
            this.itemId = itemId;
            this.name = name;
            this.unitPrice = unitPrice;
            this.quantity = quantity;
        }

        public BigDecimal subtotalDecimal() {
            if (quantity <= 0 || !Double.isFinite(unitPrice) || unitPrice < 0) {
                return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            }
            return BigDecimal.valueOf(unitPrice)
                    .multiply(BigDecimal.valueOf(quantity))
                    .setScale(2, RoundingMode.HALF_UP);
        }

        public double subtotal() {
            return subtotalDecimal().doubleValue();
        }
    }

    public List<LineItem> items = new ArrayList<>();
    public double totalPrice = 0.0;
    public long createdAtEpochMs = System.currentTimeMillis();

    public Order() {}

    public Order(List<LineItem> items) {
        if (items != null) {
            this.items = new ArrayList<>(items);
        }
        recalculateTotal();
    }

    public void addItem(MenuItem item, int quantity) {
        if (item == null || quantity <= 0 || !Double.isFinite(item.getPrice()) || item.getPrice() < 0) {
            return;
        }
        for (LineItem existing : items) {
            if (existing != null && existing.itemId == item.getItemId() && Objects.equals(existing.name, item.getName())) {
                existing.quantity = (int) Math.min(Integer.MAX_VALUE, (long) existing.quantity + quantity);
                recalculateTotal();
                return;
            }
        }
        items.add(new LineItem(item.getItemId(), item.getName(), item.getPrice(), quantity));
        recalculateTotal();
    }

    public BigDecimal recalculateTotalDecimal() {
        BigDecimal sum = BigDecimal.ZERO;
        if (items != null) {
            for (LineItem item : items) {
                if (item != null && item.quantity > 0 && Double.isFinite(item.unitPrice) && item.unitPrice >= 0) {
                    sum = sum.add(item.subtotalDecimal());
                }
            }
        }
        BigDecimal scaled = sum.setScale(2, RoundingMode.HALF_UP);
        this.totalPrice = scaled.doubleValue();
        return scaled;
    }

    public void recalculateTotal() {
        recalculateTotalDecimal();
    }

    /**
     * Validates allowed forward status transitions in the order lifecycle.
     */
    public static boolean isValidTransition(Status from, Status to) {
        if (from == null || to == null) {
            return false;
        }
        return switch (from) {
            case SENT -> to == Status.PREPARING || to == Status.DRIVER_ASSIGNMENT || to == Status.CANCELLED;
            case PREPARING -> to == Status.DRIVER_ASSIGNMENT || to == Status.CANCELLED;
            case DRIVER_ASSIGNMENT -> to == Status.DELIVERY || to == Status.CANCELLED;
            case DELIVERY -> to == Status.DELIVERED || to == Status.CANCELLED;
            case DELIVERED -> to == Status.RECEIVED;
            case RECEIVED, CANCELLED -> false;
        };
    }
}
