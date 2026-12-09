package morsel.model.data;

import java.util.HashSet;
import java.util.Set;

/**
 * Order entry. Can be active/inactive specified
 * by the given activeStatus. Stores an order ID
 * for convenient tracking.
 */
public class OrderEntry {
    public Order order;
    public long orderId;
    public long customerId;
    public long riderId = -1;
    public long merchantId;
    public long lastStateUpdateId;
    public Order.Status status = Order.Status.SENT;
    public Set<Long> rejectedRiderIds = new HashSet<>();

    public OrderEntry() {}

    public OrderEntry(Order o, long oid, long cid, long mid) {
        this.order = o;
        this.orderId = oid;
        this.customerId = cid;
        this.merchantId = mid;
        this.riderId = -1;
        this.status = Order.Status.SENT;
        this.lastStateUpdateId = cid;
        this.rejectedRiderIds = new HashSet<>();
    }
}
