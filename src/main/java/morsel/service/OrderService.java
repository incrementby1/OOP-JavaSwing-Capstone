package morsel.service;

import com.fasterxml.jackson.core.type.TypeReference;
import morsel.model.actors.Rider;
import morsel.model.data.Order;
import morsel.model.data.OrderEntry;
import morsel.model.exceptions.EmptyCartException;
import morsel.model.exceptions.NoSuchOrderException;
import morsel.model.exceptions.OrderAlreadyCancelledException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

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

    public synchronized OrderEntry createOrder(Order order, long merchant, long customer) throws IOException {
        if (order == null || order.items == null || order.items.isEmpty()) {
            throw new EmptyCartException("Cannot place an empty order.");
        }
        if (merchant < 0 || customer < 0) {
            throw new IllegalArgumentException("Invalid merchant or customer ID.");
        }
        order.recalculateTotal();
        if (order.createdAtEpochMs <= 0) {
            order.createdAtEpochMs = System.currentTimeMillis();
        }
        HashMap<Long, OrderEntry> store = orderStore.readFrom();
        long orderId = idGenerator.nextOrderId();
        OrderEntry entry = new OrderEntry(order, orderId, customer, merchant);
        store.put(orderId, entry);
        orderStore.writeTo(store);
        return entry;
    }

    public synchronized boolean updateOrderStatus(long uuid, long orderId, Order.Status status)
            throws IOException, OrderAlreadyCancelledException {
        if (status == null) {
            throw new IllegalArgumentException("Order status cannot be null.");
        }
        HashMap<Long, OrderEntry> store = orderStore.readFrom();
        OrderEntry entry = store.get(orderId);
        if (entry == null) {
            return false;
        }
        if (entry.status == Order.Status.CANCELLED) {
            throw new OrderAlreadyCancelledException("");
        }
        if (uuid < 0 || (uuid != entry.customerId && uuid != entry.merchantId && (entry.riderId < 0 || uuid != entry.riderId))) {
            throw new IllegalStateException("User is not authorized to update this order.");
        }
        if (!isAuthorizedForStatusTransition(uuid, entry, status)) {
            throw new IllegalStateException("User is not authorized to set status to " + status + ".");
        }
        if (entry.status != status && !Order.isValidTransition(entry.status, status)) {
            throw new IllegalStateException("Cannot change order status from " + entry.status + " to " + status + ".");
        }
        entry.lastStateUpdateId = uuid;
        entry.status = status;
        orderStore.writeTo(store);
        return true;
    }

    private boolean isAuthorizedForStatusTransition(long uuid, OrderEntry entry, Order.Status targetStatus) {
        return switch (targetStatus) {
            case PREPARING, DRIVER_ASSIGNMENT -> uuid == entry.merchantId;
            case DELIVERY, DELIVERED -> entry.riderId >= 0 && uuid == entry.riderId;
            case RECEIVED -> uuid == entry.customerId;
            case CANCELLED -> uuid == entry.customerId || uuid == entry.merchantId;
            case SENT -> false;
        };
    }

    public synchronized List<OrderEntry> getManagedOrders(long userId) throws IOException {
        if (userId < 0) {
            return List.of();
        }
        return orderStore.readFrom().values().stream()
                .filter(e -> e != null && (e.customerId == userId || e.merchantId == userId || (e.riderId >= 0 && e.riderId == userId)))
                .sorted(Comparator.comparingLong(e -> e.orderId))
                .toList();
    }

    public synchronized Order.Status getOrderStatus(long orderId) throws IOException, NoSuchOrderException {
        OrderEntry entry = orderStore.readFrom().get(orderId);
        if (entry == null) {
            throw new NoSuchOrderException("");
        }
        return entry.status;
    }

    public synchronized List<OrderEntry> getAllOrders() throws IOException {
        return orderStore.readFrom().values().stream()
                .filter(Objects::nonNull)
                .sorted(Comparator.comparingLong(e -> e.orderId))
                .toList();
    }

    public synchronized long getMaxOrderId() throws IOException {
        return orderStore.readFrom().values().stream()
                .filter(Objects::nonNull)
                .mapToLong(e -> e.orderId)
                .max()
                .orElse(-1L);
    }

    public synchronized void registerActiveRider(Rider rider) throws IOException {
        if (rider == null || rider.getUuid() < 0) {
            throw new IllegalArgumentException("Invalid rider.");
        }
        HashMap<Long, Rider> store = activeRiderStore.readFrom();
        if (store.containsKey(rider.getUuid())) {
            throw new IllegalStateException("Rider is already registered as active.");
        }
        store.put(rider.getUuid(), rider);
        activeRiderStore.writeTo(store);
    }

    public synchronized boolean unregisterActiveRider(long riderUuid) throws IOException {
        HashMap<Long, Rider> store = activeRiderStore.readFrom();
        if (store.remove(riderUuid) == null) {
            return false;
        }
        activeRiderStore.writeTo(store);
        releaseAssignedDriverOrders(riderUuid, store);
        return true;
    }

    public synchronized void updateRiderAvailability(Rider rider, boolean isAvailable) throws IOException {
        if (rider == null || rider.getUuid() < 0) {
            throw new IllegalArgumentException("Invalid rider.");
        }
        HashMap<Long, Rider> store = activeRiderStore.readFrom();
        if (isAvailable) {
            store.put(rider.getUuid(), rider);
            activeRiderStore.writeTo(store);
        } else {
            store.remove(rider.getUuid());
            activeRiderStore.writeTo(store);
            releaseAssignedDriverOrders(rider.getUuid(), store);
        }
    }

    public synchronized void updateActiveRiderUsername(long riderUuid, String newUsername) throws IOException {
        HashMap<Long, Rider> store = activeRiderStore.readFrom();
        Rider existing = store.get(riderUuid);
        if (existing != null) {
            existing.setUsername(newUsername);
            activeRiderStore.writeTo(store);
        }
    }

    public synchronized List<Rider> getActiveRiders() throws IOException {
        return new ArrayList<>(activeRiderStore.readFrom().values());
    }

    public synchronized boolean assignActiveRider(long orderId)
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
        if (order.status != Order.Status.DRIVER_ASSIGNMENT) {
            throw new IllegalStateException("Order #" + orderId + " is not awaiting driver assignment.");
        }
        if (assignBestEligibleRider(order, orders, riders)) {
            orderStore.writeTo(orders);
            return true;
        }
        return false;
    }

    public synchronized List<OrderEntry> getAvailableDeliveriesForRider(long riderUuid) throws IOException {
        if (riderUuid < 0) {
            return List.of();
        }
        return orderStore.readFrom().values().stream()
                .filter(e -> e != null
                        && e.status == Order.Status.DRIVER_ASSIGNMENT
                        && (e.riderId == -1 || e.riderId == riderUuid)
                        && (e.rejectedRiderIds == null || !e.rejectedRiderIds.contains(riderUuid)))
                .sorted(Comparator.comparingLong(e -> e.orderId))
                .toList();
    }

    public synchronized boolean acceptDelivery(long riderUuid, long orderId)
            throws IOException, OrderAlreadyCancelledException {
        if (riderUuid < 0) {
            return false;
        }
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
        if (entry.riderId != -1 && entry.riderId != riderUuid) {
            return false;
        }
        entry.riderId = riderUuid;
        entry.status = Order.Status.DELIVERY;
        entry.lastStateUpdateId = riderUuid;
        if (entry.rejectedRiderIds != null) {
            entry.rejectedRiderIds.remove(riderUuid);
        }
        orderStore.writeTo(store);
        return true;
    }

    public synchronized boolean rejectDelivery(long riderUuid, long orderId) throws IOException {
        if (riderUuid < 0) {
            return false;
        }
        HashMap<Long, OrderEntry> store = orderStore.readFrom();
        OrderEntry entry = store.get(orderId);
        if (entry == null || entry.status != Order.Status.DRIVER_ASSIGNMENT) {
            return false;
        }
        if (entry.riderId != -1 && entry.riderId != riderUuid) {
            return false;
        }
        if (entry.rejectedRiderIds == null) {
            entry.rejectedRiderIds = new HashSet<>();
        }
        boolean added = entry.rejectedRiderIds.add(riderUuid);
        boolean wasAssigned = entry.riderId == riderUuid;
        if (!added && !wasAssigned) {
            return false;
        }
        if (wasAssigned) {
            entry.riderId = -1;
            HashMap<Long, Rider> riders = activeRiderStore.readFrom();
            assignBestEligibleRider(entry, store, riders);
        }
        entry.lastStateUpdateId = riderUuid;
        orderStore.writeTo(store);
        return true;
    }

    private void releaseAssignedDriverOrders(long riderUuid, HashMap<Long, Rider> activeRiders) throws IOException {
        HashMap<Long, OrderEntry> orders = orderStore.readFrom();
        boolean changed = false;
        for (OrderEntry entry : orders.values()) {
            if (entry != null && entry.status == Order.Status.DRIVER_ASSIGNMENT && entry.riderId == riderUuid) {
                entry.riderId = -1;
                assignBestEligibleRider(entry, orders, activeRiders);
                changed = true;
            }
        }
        if (changed) {
            orderStore.writeTo(orders);
        }
    }

    private boolean assignBestEligibleRider(
            OrderEntry targetOrder,
            Map<Long, OrderEntry> allOrders,
            Map<Long, Rider> activeRiders
    ) {
        if (activeRiders.isEmpty()) {
            return false;
        }
        Map<Long, Long> activeLoad = new HashMap<>();
        for (Long riderId : activeRiders.keySet()) {
            activeLoad.put(riderId, 0L);
        }
        for (OrderEntry existing : allOrders.values()) {
            if (existing != null
                    && existing.orderId != targetOrder.orderId
                    && existing.riderId >= 0
                    && activeLoad.containsKey(existing.riderId)
                    && (existing.status == Order.Status.DRIVER_ASSIGNMENT || existing.status == Order.Status.DELIVERY)) {
                activeLoad.merge(existing.riderId, 1L, Long::sum);
            }
        }

        Rider chosen = activeRiders.values().stream()
                .filter(Objects::nonNull)
                .filter(r -> targetOrder.rejectedRiderIds == null || !targetOrder.rejectedRiderIds.contains(r.getUuid()))
                .min(Comparator.comparingLong((Rider r) -> activeLoad.getOrDefault(r.getUuid(), 0L))
                        .thenComparingLong(Rider::getUuid))
                .orElse(null);

        if (chosen == null) {
            return false;
        }
        targetOrder.riderId = chosen.getUuid();
        return true;
    }
}
