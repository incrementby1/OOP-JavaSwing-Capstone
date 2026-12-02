package morsel.model.data;

import java.util.ArrayList;
import java.util.List;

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

        public double subtotal() {
            return unitPrice * quantity;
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
        if (item == null || quantity <= 0) {
            return;
        }
        for (LineItem existing : items) {
            if (existing.itemId == item.getItemId() && existing.name != null && existing.name.equals(item.getName())) {
                existing.quantity += quantity;
                recalculateTotal();
                return;
            }
        }
        items.add(new LineItem(item.getItemId(), item.getName(), item.getPrice(), quantity));
        recalculateTotal();
    }

    public void recalculateTotal() {
        double sum = 0.0;
        for (LineItem item : items) {
            sum += item.subtotal();
        }
        this.totalPrice = sum;
    }
}
