package morsel.service;

import com.fasterxml.jackson.core.type.TypeReference;
import morsel.model.actors.Rider;
import morsel.model.data.Order;
import morsel.model.data.OrderEntry;
import morsel.model.exceptions.NoSuchOrderException;
import morsel.model.exceptions.OrderAlreadyCancelledException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Manages order lifecycle transitions and active rider dispatch.
 */
public class OrderService {

    private final IdGenerator idGenerator;
    private final StorageService<HashMap<Long, OrderEntry>> orderStore;
    private final StorageService<HashMap<Long, Rider>> activeRiderStore;

    public OrderService(String dataDir, IdGenerator idGenerator) throws IOException {
        this.idGenerator = idGenerator;
        this.orderStore = new StorageService<>(
                dataDir + "/orderStore.json",
                new TypeReference<>() {},
                HashMap::new
        );
        this.activeRiderStore = new StorageService<>(
                dataDir + "/activeRiderStore.json",
                new TypeReference<>() {},
                HashMap::new
        );
    }

    public OrderEntry createOrder(Order order, long merchant, long customer) throws IOException {
        assert order != null;
        HashMap<Long, OrderEntry> store = orderStore.readFrom();
        long orderId = idGenerator.nextOrderId();
        OrderEntry entry = new OrderEntry(order, orderId, customer, merchant);
        store.put(orderId, entry);
        orderStore.writeTo(store);
        return entry;
    }

    public boolean updateOrderStatus(long uuid, long orderId, Order.Status status)
            throws IOException, OrderAlreadyCancelledException {
        HashMap<Long, OrderEntry> store = orderStore.readFrom();
        OrderEntry entry = store.get(orderId);
        if (entry == null) {
            return false;
        }
        if (entry.status == Order.Status.CANCELLED) {
            throw new OrderAlreadyCancelledException("");
        }
        if (uuid != entry.customerId && uuid != entry.merchantId && uuid != entry.riderId) {
            throw new IllegalStateException("");
        }
        if (entry.status != status && !Order.isValidTransition(entry.status, status)) {
            throw new IllegalStateException("Cannot change order status from " + entry.status + " to " + status + ".");
        }
        entry.lastStateUpdateId = uuid;
        entry.status = status;
        orderStore.writeTo(store);
        return true;
    }

    public List<OrderEntry> getManagedOrders(long userId) throws IOException {
        return orderStore.readFrom().values().stream()
                .filter(e -> e != null && (e.customerId == userId || e.merchantId == userId || e.riderId == userId))
                .toList();
    }

    public Order.Status getOrderStatus(long orderId) throws IOException, NoSuchOrderException {
        OrderEntry entry = orderStore.readFrom().get(orderId);
        if (entry == null) {
            throw new NoSuchOrderException("");
        }
        return entry.status;
    }

    public List<OrderEntry> getAllOrders() throws IOException {
        return new ArrayList<>(orderStore.readFrom().values());
    }

    public void registerActiveRider(Rider rider) throws IOException {
        assert rider != null;
        HashMap<Long, Rider> store = activeRiderStore.readFrom();
        if (store.containsKey(rider.getUuid())) {
            throw new IllegalStateException("");
        }
        store.put(rider.getUuid(), rider);
        activeRiderStore.writeTo(store);
    }

    public boolean unregisterActiveRider(long riderUuid) throws IOException {
        HashMap<Long, Rider> store = activeRiderStore.readFrom();
        if (store.remove(riderUuid) == null) {
            return false;
        }
        activeRiderStore.writeTo(store);
        return true;
    }

    public void updateRiderAvailability(Rider rider, boolean isAvailable) throws IOException {
        assert rider != null;
        HashMap<Long, Rider> store = activeRiderStore.readFrom();
        if (isAvailable) {
            store.put(rider.getUuid(), rider);
        } else {
            store.remove(rider.getUuid());
        }
        activeRiderStore.writeTo(store);
    }

    public List<Rider> getActiveRiders() throws IOException {
        return new ArrayList<>(activeRiderStore.readFrom().values());
    }

    public boolean assignActiveRider(long orderId)
            throws IOException, NoSuchOrderException, OrderAlreadyCancelledException {
        HashMap<Long, OrderEntry> orders = orderStore.readFrom();
        HashMap<Long, Rider> riders = activeRiderStore.readFrom();
        OrderEntry order = orders.get(orderId);
        if (order == null) {
            throw new NoSuchOrderException("");
        }
        if (order.status == Order.Status.CANCELLED) {
            throw new OrderAlreadyCancelledException("");
        }
        if (riders.isEmpty()) {
            return false;
        }
        order.riderId = riders.values().iterator().next().getUuid();
        orderStore.writeTo(orders);
        return true;
    }

    public List<OrderEntry> getAvailableDeliveriesForRider(long riderUuid) throws IOException {
        return orderStore.readFrom().values().stream()
                .filter(e -> e != null
                        && e.status == Order.Status.DRIVER_ASSIGNMENT
                        && (e.riderId == -1 || e.riderId == riderUuid))
                .toList();
    }

    public boolean acceptDelivery(long riderUuid, long orderId)
            throws IOException, OrderAlreadyCancelledException {
        HashMap<Long, OrderEntry> store = orderStore.readFrom();
        OrderEntry entry = store.get(orderId);
        if (entry == null) {
            return false;
        }
        if (entry.status == Order.Status.CANCELLED) {
            throw new OrderAlreadyCancelledException("");
        }
        if (entry.status != Order.Status.DRIVER_ASSIGNMENT) {
            return false;
        }
        entry.riderId = riderUuid;
        entry.status = Order.Status.DELIVERY;
        entry.lastStateUpdateId = riderUuid;
        orderStore.writeTo(store);
        return true;
    }

    public boolean rejectDelivery(long riderUuid, long orderId) throws IOException {
        HashMap<Long, OrderEntry> store = orderStore.readFrom();
        OrderEntry entry = store.get(orderId);
        if (entry == null || entry.status != Order.Status.DRIVER_ASSIGNMENT || entry.riderId != riderUuid) {
            return false;
        }
        entry.riderId = -1;
        entry.lastStateUpdateId = riderUuid;
        orderStore.writeTo(store);
        return true;
    }
}
