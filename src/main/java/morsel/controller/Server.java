
package morsel.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import morsel.model.actors.Actor;
import morsel.model.actors.Rider;
import morsel.model.data.Order;
import morsel.model.data.UserEntry;
import morsel.model.data.MenuItem;
import morsel.model.data.OrderEntry;
import morsel.model.exceptions.*;
import morsel.service.StorageService;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

public class Server {

    private static class SharedState {
        public long uuid = 0;
        public long oid = 0;
        public long mid = 1;
    }

    private static final long MAX_MENU_IMAGE_SIZE = 8L * 1024 * 1024;

    private final String dataDir;
    private MessageDigest md;

    private StorageService<SharedState> stateStore;
    private StorageService<HashMap<String, UserEntry>> userStore;
    private StorageService<HashMap<Long, OrderEntry>> orderStore;
    private StorageService<HashMap<Long, Rider>> activeRiderStore;
    private StorageService<List<MenuItem>> catalogStore;

    public Server() {
        this("runtimeData");
    }

    public Server(String dataDir) {
        this.dataDir = dataDir;
    }

    public void run() throws NoSuchAlgorithmException, IOException {
        Files.createDirectories(Path.of(dataDir));

        md = MessageDigest.getInstance("SHA-256");

        stateStore = new StorageService<>(
                dataDir + "/sharedState.json",
                new TypeReference<>() {},
                SharedState::new
        );

        userStore = new StorageService<>(
                dataDir + "/userStore.json",
                new TypeReference<>() {},
                HashMap::new
        );

        orderStore = new StorageService<>(
                dataDir + "/orderStore.json",
                new TypeReference<>() {},
                HashMap::new
        );

        activeRiderStore = new StorageService<>(
                dataDir + "/activeRiderStore.json",
                new TypeReference<>() {},
                HashMap::new
        );

        catalogStore = new StorageService<>(
                dataDir + "/catalogStore.json",
                new TypeReference<>() {},
                ArrayList::new
        );

        // Create the writable image folder in the project root.
        Files.createDirectories(getMenuImageDirectory());

        HashMap<String, UserEntry> users = userStore.readFrom();

        if (users.isEmpty()) {
            try {
                registerCredentials(
                        "admin",
                        "admin123",
                        "admin123",
                        Actor.Role.ADMIN
                );
            } catch (UnlikeValidationPasswordException
                     | UserAlreadyExistsException ignored) {
            }
        }
    }

    // =========================================================
    // IMAGE STORAGE
    // =========================================================

    /**
     * Returns the writable menu image directory.
     *
     * Images are stored in:
     * resources/menu-images/
     *
     * This is a project-level folder, not src/main/resources.
     */
    private Path getMenuImageDirectory() {
        return Path.of(
                "src",
                "main",
                "resources",
                "menu-images"
        ).toAbsolutePath().normalize();
    }

    /**
     * Saves a menu image to resources/menu-images/.
     *
     * Returns a relative path suitable for MenuItem.imagePath.
     */
    public String saveMenuItemImage(
            byte[] imageBytes,
            String originalFileName
    ) throws IOException {

        if (imageBytes == null || imageBytes.length == 0) {
            throw new IOException("No image was selected.");
        }

        if (imageBytes.length > MAX_MENU_IMAGE_SIZE) {
            throw new IOException("Image must be 8 MB or smaller.");
        }

        if (originalFileName == null || originalFileName.isBlank()) {
            throw new IOException("Invalid image filename.");
        }

        String lowerName = originalFileName.toLowerCase();
        String extension;

        if (lowerName.endsWith(".jpg")
                || lowerName.endsWith(".jpeg")) {
            extension = ".jpg";
        } else if (lowerName.endsWith(".png")) {
            extension = ".png";
        } else if (lowerName.endsWith(".gif")) {
            extension = ".gif";
        } else {
            throw new IOException(
                    "Only JPG, JPEG, PNG, and GIF images are supported."
            );
        }

        if (ImageIO.read(new ByteArrayInputStream(imageBytes)) == null) {
            throw new IOException("The selected file is not a valid image.");
        }

        Path imageDirectory = getMenuImageDirectory();
        Files.createDirectories(imageDirectory);

        String fileName = UUID.randomUUID() + extension;
        Path destination = imageDirectory.resolve(fileName).normalize();

        if (!destination.startsWith(imageDirectory)) {
            throw new IOException("Invalid image destination.");
        }

        Files.write(destination, imageBytes);

        return "menu-images/" + fileName;
    }

    /**
     * Loads an uploaded menu image.
     *
     * Returns null if the image is missing or invalid.
     */
    public byte[] getMenuImageBytes(String relativePath)
            throws IOException {

        if (relativePath == null || relativePath.isBlank()) {
            return null;
        }

        String cleanPath = relativePath.replace("\\", "/");

        if (cleanPath.startsWith("resources/")) {
            cleanPath = cleanPath.substring("resources/".length());
        }

        if (cleanPath.startsWith("menu-images/")) {
            cleanPath = cleanPath.substring("menu-images/".length());
        }

        Path imageDirectory = getMenuImageDirectory();

        Path imagePath = imageDirectory
                .resolve(cleanPath)
                .normalize();

        if (!imagePath.startsWith(imageDirectory)) {
            return null;
        }

        if (!Files.isRegularFile(imagePath)) {
            return null;
        }

        long size = Files.size(imagePath);

        if (size <= 0 || size > MAX_MENU_IMAGE_SIZE) {
            return null;
        }

        return Files.readAllBytes(imagePath);
    }

    // =========================================================
    // AUTHENTICATION
    // =========================================================

    public void registerCredentials(
            String user,
            String pass,
            String vpass,
            Actor.Role role
    ) throws UnlikeValidationPasswordException,
            IOException,
            UserAlreadyExistsException {

        assert user != null && pass != null
                && vpass != null && role != null;

        if (!pass.equals(vpass)) {
            throw new UnlikeValidationPasswordException("");
        }

        SharedState state = stateStore.readFrom();
        HashMap<String, UserEntry> store = userStore.readFrom();

        if (store.containsKey(user)) {
            throw new UserAlreadyExistsException("");
        }

        long uuid = state.uuid++;

        byte[] rawBytes = md.digest(
                pass.getBytes(StandardCharsets.UTF_8)
        );

        String hashedPassword = Base64.getEncoder()
                .encodeToString(rawBytes);

        store.put(
                user,
                new UserEntry(user, hashedPassword, role, uuid)
        );

        userStore.writeTo(store);
        stateStore.writeTo(state);
    }

    public UserEntry validateCredentials(String user, String pass)
            throws InvalidCredentialsException,
            IOException,
            IllegalStateException {

        assert user != null && pass != null;

        HashMap<String, UserEntry> store = userStore.readFrom();

        if (!store.containsKey(user)) {
            throw new InvalidCredentialsException("");
        }

        UserEntry ae = store.get(user);

        if (ae == null) {
            throw new IllegalStateException("");
        }

        byte[] rawBytes = md.digest(
                pass.getBytes(StandardCharsets.UTF_8)
        );

        String hashedPassword = Base64.getEncoder()
                .encodeToString(rawBytes);

        if (!ae.hashedPassword.equals(hashedPassword)) {
            throw new InvalidCredentialsException("");
        }

        return ae;
    }

    public void deleteCredentials(String user, String pass)
            throws InvalidCredentialsException,
            IOException,
            IllegalStateException {

        assert user != null && pass != null;

        HashMap<String, UserEntry> store = userStore.readFrom();

        if (!store.containsKey(user)) {
            throw new InvalidCredentialsException("");
        }

        UserEntry ae = store.get(user);

        if (ae == null) {
            throw new IllegalStateException("");
        }

        byte[] rawBytes = md.digest(
                pass.getBytes(StandardCharsets.UTF_8)
        );

        String hashedPassword = Base64.getEncoder()
                .encodeToString(rawBytes);

        if (!ae.hashedPassword.equals(hashedPassword)) {
            throw new InvalidCredentialsException("");
        }

        store.remove(user);
        userStore.writeTo(store);
    }

    // =========================================================
    // ORDERS
    // =========================================================

    public OrderEntry createOrder(
            Order order,
            long merchant,
            long customer
    ) throws IOException {

        assert order != null;

        SharedState state = stateStore.readFrom();
        HashMap<Long, OrderEntry> store = orderStore.readFrom();

        long orderId = state.oid++;

        OrderEntry oe = new OrderEntry(
                order,
                orderId,
                customer,
                merchant
        );

        store.put(orderId, oe);

        orderStore.writeTo(store);
        stateStore.writeTo(state);

        return oe;
    }

    public boolean updateOrderStatus(
            long uuid,
            long orderId,
            Order.Status status
    ) throws IOException,
            OrderAlreadyCancelledException,
            IllegalStateException {

        HashMap<Long, OrderEntry> store = orderStore.readFrom();
        OrderEntry entry = store.get(orderId);

        if (entry == null) {
            return false;
        }

        if (entry.status == Order.Status.CANCELLED) {
            throw new OrderAlreadyCancelledException("");
        }

        if (uuid != entry.customerId
                && uuid != entry.merchantId
                && uuid != entry.riderId) {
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

    public List<OrderEntry> getManagedOrders(long userId)
            throws IOException {

        HashMap<Long, OrderEntry> store = orderStore.readFrom();

        return store.values().stream()
                .filter(entry -> entry != null && (
                        entry.customerId == userId
                                || entry.merchantId == userId
                                || entry.riderId == userId
                ))
                .toList();
    }

    public Order.Status getOrderStatus(long orderId)
            throws IOException, NoSuchOrderException {

        HashMap<Long, OrderEntry> store = orderStore.readFrom();

        if (!store.containsKey(orderId)) {
            throw new NoSuchOrderException("");
        }

        return store.get(orderId).status;
    }

    // =========================================================
    // RIDERS
    // =========================================================

    public void registerActiveRider(Rider rider)
            throws IOException, IllegalStateException {

        assert rider != null;

        HashMap<Long, Rider> store = activeRiderStore.readFrom();

        if (store.containsKey(rider.getUuid())) {
            throw new IllegalStateException("");
        }

        store.put(rider.getUuid(), rider);
        activeRiderStore.writeTo(store);
    }

    public boolean unregisterActiveRider(long riderUuid)
            throws IOException {

        HashMap<Long, Rider> store = activeRiderStore.readFrom();

        if (!store.containsKey(riderUuid)) {
            return false;
        }

        store.remove(riderUuid);
        activeRiderStore.writeTo(store);

        return true;
    }

    public void updateRiderAvailability(
            Rider rider,
            boolean isAvailable
    ) throws IOException {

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
        HashMap<Long, Rider> store = activeRiderStore.readFrom();
        return new ArrayList<>(store.values());
    }

    public boolean assignActiveRider(long orderId)
            throws IOException,
            NoSuchOrderException,
            OrderAlreadyCancelledException {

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

        Rider assigned = riders.values().iterator().next();
        order.riderId = assigned.getUuid();

        orderStore.writeTo(orders);

        return true;
    }

    public List<OrderEntry> getAvailableDeliveriesForRider(
            long riderUuid
    ) throws IOException {

        HashMap<Long, OrderEntry> store = orderStore.readFrom();

        return store.values().stream()
                .filter(entry -> entry != null
                        && entry.status == Order.Status.DRIVER_ASSIGNMENT
                        && (entry.riderId == -1
                        || entry.riderId == riderUuid))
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

    public boolean rejectDelivery(long riderUuid, long orderId)
            throws IOException {

        HashMap<Long, OrderEntry> store = orderStore.readFrom();
        OrderEntry entry = store.get(orderId);

        if (entry == null
                || entry.status != Order.Status.DRIVER_ASSIGNMENT) {
            return false;
        }

        if (entry.riderId == riderUuid) {
            entry.riderId = -1;
            entry.lastStateUpdateId = riderUuid;

            orderStore.writeTo(store);

            return true;
        }

        return false;
    }

    // =========================================================
    // MENU CATALOG
    // =========================================================

    public List<MenuItem> getCatalog() throws IOException {
        return catalogStore.readFrom();
    }

    public List<MenuItem> searchCatalog(String query)
            throws IOException {

        List<MenuItem> all = catalogStore.readFrom();

        if (query == null || query.isBlank()) {
            return all;
        }

        String q = query.toLowerCase().trim();

        return all.stream()
                .filter(item -> (item.getName() != null && item.getName().toLowerCase().contains(q))
                        || (item.getDescription() != null && item.getDescription().toLowerCase().contains(q))
                        || (item.getCategory() != null && item.getCategory().toLowerCase().contains(q)))
                .toList();
    }

    public void addMenuItem(MenuItem item) throws IOException {
        assert item != null;

        SharedState state = stateStore.readFrom();

        if (item.getItemId() <= 0) {
            item.setItemId(state.mid++);
            stateStore.writeTo(state);
        }

        List<MenuItem> catalog = catalogStore.readFrom();

        catalog.add(item);
        catalogStore.writeTo(catalog);
    }

    public boolean updateMenuItemById(
            long itemId,
            MenuItem updatedItem
    ) throws IOException {

        assert updatedItem != null;

        List<MenuItem> catalog = catalogStore.readFrom();

        for (int i = 0; i < catalog.size(); i++) {
            if (catalog.get(i).getItemId() == itemId) {
                updatedItem.setItemId(itemId);
                catalog.set(i, updatedItem);

                catalogStore.writeTo(catalog);

                return true;
            }
        }

        return false;
    }

    public boolean removeMenuItemById(long itemId)
            throws IOException {

        List<MenuItem> catalog = catalogStore.readFrom();

        boolean removed = catalog.removeIf(
                item -> item.getItemId() == itemId
        );

        if (removed) {
            catalogStore.writeTo(catalog);
        }

        return removed;
    }

    public boolean updateMenuItem(
            int index,
            MenuItem updatedItem
    ) throws IOException {

        assert updatedItem != null;

        List<MenuItem> catalog = catalogStore.readFrom();

        if (index < 0 || index >= catalog.size()) {
            return false;
        }

        updatedItem.setItemId(catalog.get(index).getItemId());
        catalog.set(index, updatedItem);

        catalogStore.writeTo(catalog);

        return true;
    }

    public boolean removeMenuItem(int index)
            throws IOException {

        List<MenuItem> catalog = catalogStore.readFrom();

        if (index < 0 || index >= catalog.size()) {
            return false;
        }

        catalog.remove(index);
        catalogStore.writeTo(catalog);

        return true;
    }

    public List<MenuItem> getMerchantMenu(long merchantId)
            throws IOException {

        List<MenuItem> all = catalogStore.readFrom();

        return all.stream()
                .filter(item -> item.getMerchantId() == merchantId)
                .toList();
    }

    public List<MenuItem> getAllMenuItems() throws IOException {
        return catalogStore.readFrom();
    }

    // =========================================================
    // USER AND ORDER RETRIEVAL
    // =========================================================

    public HashMap<String, UserEntry> getAllUsers()
            throws IOException {
        return userStore.readFrom();
    }

    public List<OrderEntry> getAllOrders() throws IOException {
        HashMap<Long, OrderEntry> store = orderStore.readFrom();
        return new ArrayList<>(store.values());
    }

    // =========================================================
    // ACCOUNT MANAGEMENT
    // =========================================================

    public void updatePassword(
            String username,
            String currentPass,
            String newPass,
            String confirmPass
    ) throws InvalidCredentialsException,
            UnlikeValidationPasswordException,
            IOException {

        assert username != null && currentPass != null
                && newPass != null && confirmPass != null;

        if (!newPass.equals(confirmPass)) {
            throw new UnlikeValidationPasswordException("");
        }

        HashMap<String, UserEntry> store = userStore.readFrom();
        UserEntry entry = store.get(username);

        if (entry == null) {
            throw new InvalidCredentialsException("");
        }

        String currentHash = Base64.getEncoder().encodeToString(
                md.digest(currentPass.getBytes(StandardCharsets.UTF_8))
        );

        if (!entry.hashedPassword.equals(currentHash)) {
            throw new InvalidCredentialsException("");
        }

        entry.hashedPassword = Base64.getEncoder().encodeToString(
                md.digest(newPass.getBytes(StandardCharsets.UTF_8))
        );

        userStore.writeTo(store);
    }

    public void updateUsername(
            String oldUsername,
            String newUsername
    ) throws NoSuchUserException,
            UserAlreadyExistsException,
            IOException {

        assert oldUsername != null && newUsername != null;

        HashMap<String, UserEntry> store = userStore.readFrom();
        UserEntry entry = store.get(oldUsername);

        if (entry == null) {
            throw new NoSuchUserException("");
        }

        if (oldUsername.equals(newUsername)) {
            return;
        }

        if (store.containsKey(newUsername)) {
            throw new UserAlreadyExistsException("");
        }

        store.remove(oldUsername);
        entry.username = newUsername;
        store.put(newUsername, entry);

        userStore.writeTo(store);
    }
}
