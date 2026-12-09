package morsel.controller;

import morsel.model.actors.Actor;
import morsel.model.actors.Rider;
import morsel.model.data.MenuItem;
import morsel.model.data.Order;
import morsel.model.data.OrderEntry;
import morsel.model.data.UserEntry;
import morsel.model.exceptions.InvalidCredentialsException;
import morsel.model.exceptions.NoSuchOrderException;
import morsel.model.exceptions.NoSuchUserException;
import morsel.model.exceptions.OrderAlreadyCancelledException;
import morsel.model.exceptions.UnlikeValidationPasswordException;
import morsel.model.exceptions.UserAlreadyExistsException;
import morsel.service.AuthService;
import morsel.service.CatalogService;
import morsel.service.IdGenerator;
import morsel.service.OrderService;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.List;

/**
 * Facade over focused domain services: AuthService, CatalogService, OrderService, and IdGenerator.
 */
public class Server {

    private final String dataDir;
    private AuthService authService;
    private CatalogService catalogService;
    private OrderService orderService;

    public Server() {
        this("runtimeData");
    }

    public Server(String dataDir) {
        this.dataDir = dataDir;
    }

    public void run() throws NoSuchAlgorithmException, IOException {
        Files.createDirectories(Path.of(dataDir));
        IdGenerator idGenerator = new IdGenerator(dataDir);
        this.authService = new AuthService(dataDir, idGenerator);
        this.catalogService = new CatalogService(dataDir, idGenerator);
        this.orderService = new OrderService(dataDir, idGenerator);
        idGenerator.ensureMinimumIds(
                authService.getMaxUserId() + 1,
                orderService.getMaxOrderId() + 1,
                catalogService.getMaxMenuItemId() + 1
        );
    }

    // Auth & Users
    public void registerCredentials(String user, String pass, String vpass, Actor.Role role)
            throws UnlikeValidationPasswordException, IOException, UserAlreadyExistsException {
        authService.registerCredentials(user, pass, vpass, role);
    }

    public UserEntry validateCredentials(String user, String pass)
            throws InvalidCredentialsException, IOException {
        return authService.validateCredentials(user, pass);
    }

    public void deleteCredentials(String user, String pass)
            throws InvalidCredentialsException, IOException {
        UserEntry deleted = authService.deleteCredentials(user, pass);
        if (deleted != null && deleted.role == Actor.Role.RIDER) {
            orderService.unregisterActiveRider(deleted.uuid);
        }
    }

    public void updatePassword(String username, String currentPass, String newPass, String confirmPass)
            throws InvalidCredentialsException, UnlikeValidationPasswordException, IOException {
        authService.updatePassword(username, currentPass, newPass, confirmPass);
    }

    public void updateUsername(String oldUsername, String newUsername)
            throws NoSuchUserException, UserAlreadyExistsException, IOException {
        UserEntry updated = authService.updateUsername(oldUsername, newUsername);
        if (updated != null && updated.role == Actor.Role.RIDER) {
            orderService.updateActiveRiderUsername(updated.uuid, updated.username);
        }
    }

    public HashMap<String, UserEntry> getAllUsers() throws IOException {
        return authService.getAllUsers();
    }

    // Catalog & Menu Images
    public String saveMenuItemImage(byte[] imageBytes, String originalFileName) throws IOException {
        return catalogService.saveMenuItemImage(imageBytes, originalFileName);
    }

    public byte[] getMenuImageBytes(String relativePath) throws IOException {
        return catalogService.getMenuImageBytes(relativePath);
    }

    public List<MenuItem> getCatalog() throws IOException {
        return catalogService.getCatalog();
    }

    public List<MenuItem> searchCatalog(String query) throws IOException {
        return catalogService.searchCatalog(query);
    }

    public void addMenuItem(MenuItem item) throws IOException {
        catalogService.addMenuItem(item);
    }

    public boolean updateMenuItemById(long itemId, MenuItem updatedItem) throws IOException {
        return catalogService.updateMenuItemById(itemId, updatedItem);
    }

    public boolean removeMenuItemById(long itemId) throws IOException {
        return catalogService.removeMenuItemById(itemId);
    }

    public List<MenuItem> getMerchantMenu(long merchantId) throws IOException {
        return catalogService.getMerchantMenu(merchantId);
    }

    public List<MenuItem> getAllMenuItems() throws IOException {
        return catalogService.getCatalog();
    }

    // Orders & Riders
    public OrderEntry createOrder(Order order, long merchant, long customer) throws IOException {
        return orderService.createOrder(order, merchant, customer);
    }

    public boolean updateOrderStatus(long uuid, long orderId, Order.Status status)
            throws IOException, OrderAlreadyCancelledException {
        return orderService.updateOrderStatus(uuid, orderId, status);
    }

    public List<OrderEntry> getManagedOrders(long userId) throws IOException {
        return orderService.getManagedOrders(userId);
    }

    public Order.Status getOrderStatus(long orderId) throws IOException, NoSuchOrderException {
        return orderService.getOrderStatus(orderId);
    }

    public List<OrderEntry> getAllOrders() throws IOException {
        return orderService.getAllOrders();
    }

    public void registerActiveRider(Rider rider) throws IOException {
        orderService.registerActiveRider(rider);
    }

    public boolean unregisterActiveRider(long riderUuid) throws IOException {
        return orderService.unregisterActiveRider(riderUuid);
    }

    public void updateRiderAvailability(Rider rider, boolean isAvailable) throws IOException {
        orderService.updateRiderAvailability(rider, isAvailable);
    }

    public List<Rider> getActiveRiders() throws IOException {
        return orderService.getActiveRiders();
    }

    public boolean assignActiveRider(long orderId)
            throws IOException, NoSuchOrderException, OrderAlreadyCancelledException {
        return orderService.assignActiveRider(orderId);
    }

    public List<OrderEntry> getAvailableDeliveriesForRider(long riderUuid) throws IOException {
        return orderService.getAvailableDeliveriesForRider(riderUuid);
    }

    public boolean acceptDelivery(long riderUuid, long orderId)
            throws IOException, OrderAlreadyCancelledException {
        return orderService.acceptDelivery(riderUuid, orderId);
    }

    public boolean rejectDelivery(long riderUuid, long orderId) throws IOException {
        return orderService.rejectDelivery(riderUuid, orderId);
    }
}
