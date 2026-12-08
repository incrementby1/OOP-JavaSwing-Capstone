package morsel;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import morsel.controller.Server;
import morsel.model.actors.Actor;
import morsel.model.actors.Rider;
import morsel.model.data.MenuItem;
import morsel.model.data.Order;
import morsel.model.data.OrderEntry;
import morsel.model.data.UserEntry;
import morsel.model.exceptions.InvalidCredentialsException;
import morsel.model.exceptions.UserAlreadyExistsException;
import morsel.view.ImageUtils;
import morsel.view.ThemeManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ServerTest {

    @TempDir
    Path tempDir;

    private Server server;

    @BeforeEach
    void setUp() throws Exception {
        server = new Server(tempDir.toString());
        server.run();
    }

    @Test
    void seedsDefaultAdminAndSupportsAuthLifecycle() throws Exception {
        UserEntry admin = server.validateCredentials("admin", "admin123");
        assertEquals(Actor.Role.ADMIN, admin.role);

        server.registerCredentials("alice", "pass123", "pass123", Actor.Role.CUSTOMER);
        assertThrows(UserAlreadyExistsException.class, () ->
            server.registerCredentials("alice", "pass123", "pass123", Actor.Role.CUSTOMER)
        );

        server.updatePassword("alice", "pass123", "newpass", "newpass");
        assertThrows(InvalidCredentialsException.class, () -> server.validateCredentials("alice", "pass123"));
        assertNotNull(server.validateCredentials("alice", "newpass"));

        server.updateUsername("alice", "alice_new");
        assertNotNull(server.validateCredentials("alice_new", "newpass"));
        assertEquals(2, server.getAllUsers().size());
    }

    @Test
    void menuItemCrudByIdDoesNotAffectOtherMerchants() throws Exception {
        MenuItem m1Item = new MenuItem("Burger", "Beef", 9.99, 10L, "Main");
        MenuItem m2Item = new MenuItem("Pasta", "Creamy", 12.50, 20L, "Main");

        server.addMenuItem(m1Item);
        server.addMenuItem(m2Item);

        assertTrue(m1Item.getItemId() > 0);
        assertNotEquals(m1Item.getItemId(), m2Item.getItemId());

        MenuItem updatedM2 = new MenuItem("Carbonara", "Bacon", 14.00, 20L, "Main");
        assertTrue(server.updateMenuItemById(m2Item.getItemId(), updatedM2));

        List<MenuItem> m1Menu = server.getMerchantMenu(10L);
        List<MenuItem> m2Menu = server.getMerchantMenu(20L);
        assertEquals(1, m1Menu.size());
        assertEquals("Burger", m1Menu.get(0).getName());
        assertEquals(1, m2Menu.size());
        assertEquals("Carbonara", m2Menu.get(0).getName());

        assertTrue(server.removeMenuItemById(m2Item.getItemId()));
        assertEquals(1, server.getMerchantMenu(10L).size());
        assertEquals(0, server.getMerchantMenu(20L).size());
    }

    @Test
    void orderAndDeliveryFullLifecycle() throws Exception {
        server.registerCredentials("cust", "pw", "pw", Actor.Role.CUSTOMER);
        server.registerCredentials("merch", "pw", "pw", Actor.Role.MERCHANT);
        server.registerCredentials("rid", "pw", "pw", Actor.Role.RIDER);

        UserEntry cust = server.validateCredentials("cust", "pw");
        UserEntry merch = server.validateCredentials("merch", "pw");
        UserEntry rid = server.validateCredentials("rid", "pw");

        MenuItem item = new MenuItem("Fries", "Crispy", 4.50, merch.uuid, "Sides");
        server.addMenuItem(item);

        Order order = new Order();
        order.addItem(item, 2);
        assertEquals(9.00, order.totalPrice, 0.001);

        OrderEntry entry = server.createOrder(order, merch.uuid, cust.uuid);
        assertEquals(Order.Status.SENT, entry.status);
        assertEquals(-1, entry.riderId);

        assertTrue(server.updateOrderStatus(merch.uuid, entry.orderId, Order.Status.PREPARING));
        assertTrue(server.updateOrderStatus(merch.uuid, entry.orderId, Order.Status.DRIVER_ASSIGNMENT));

        Rider rider = new Rider(rid.uuid);
        server.updateRiderAvailability(rider, true);
        assertTrue(server.assignActiveRider(entry.orderId));

        List<OrderEntry> available = server.getAvailableDeliveriesForRider(rid.uuid);
        assertEquals(1, available.size());

        assertTrue(server.acceptDelivery(rid.uuid, entry.orderId));
        assertEquals(Order.Status.DELIVERY, server.getOrderStatus(entry.orderId));

        assertTrue(server.updateOrderStatus(rid.uuid, entry.orderId, Order.Status.DELIVERED));
        assertTrue(server.updateOrderStatus(cust.uuid, entry.orderId, Order.Status.RECEIVED));
        assertEquals(Order.Status.RECEIVED, server.getOrderStatus(entry.orderId));
        assertEquals(1, server.getAllOrders().size());
    }

    @Test
    void menuItemImagePathPersistsAndImageUtilsScalesWithFallback() throws Exception {
        ImageUtils.clearCache();

        File sourceImage = tempDir.resolve("sample.png").toFile();
        BufferedImage img = new BufferedImage(120, 80, BufferedImage.TYPE_INT_RGB);
        assertTrue(ImageIO.write(img, "png", sourceImage));

        Path destDir = tempDir.resolve("images");
        String storedPath = ImageUtils.copyToDirectory(sourceImage, destDir);

        MenuItem item = new MenuItem("Ramen", "Rich tonkotsu broth", 13.50, 42L, "Noodles");
        item.setImagePath(storedPath);
        server.addMenuItem(item);

        Server reloadedServer = new Server(tempDir.toString());
        reloadedServer.run();
        List<MenuItem> reloaded = reloadedServer.getMerchantMenu(42L);
        assertEquals(1, reloaded.size());
        assertEquals(storedPath, reloaded.get(0).getImagePath());

        ImageIcon thumb = ImageUtils.loadThumbnail(storedPath, 48, 48);
        assertNotNull(thumb);
        assertEquals(48, thumb.getIconWidth());
        assertEquals(48, thumb.getIconHeight());

        ImageIcon fallbackNull = ImageUtils.loadThumbnail(null, 48, 48);
        assertNotNull(fallbackNull);
        assertEquals(48, fallbackNull.getIconWidth());

        ImageIcon fallbackMissing = ImageUtils.loadThumbnail("nonexistent/missing.png", 48, 48);
        assertNotNull(fallbackMissing);
        assertEquals(48, fallbackMissing.getIconWidth());
    }

    @Test
    void searchCatalogMatchesNameDescriptionAndCategory() throws Exception {
        server.addMenuItem(new MenuItem("Spicy Wings", "Crispy buffalo glaze", 8.99, 10L, "Appetizer"));
        server.addMenuItem(new MenuItem("Matcha Latte", "Creamy oat milk", 5.25, 10L, "Beverage"));

        assertEquals(1, server.searchCatalog("buffalo").size());
        assertEquals(1, server.searchCatalog("beverage").size());
        assertEquals(1, server.searchCatalog("wings").size());
        assertEquals(2, server.searchCatalog("").size());
    }

    @Test
    void rejectsInvalidBackwardOrderTransitions() throws Exception {
        server.registerCredentials("cust2", "pw", "pw", Actor.Role.CUSTOMER);
        server.registerCredentials("merch2", "pw", "pw", Actor.Role.MERCHANT);
        server.registerCredentials("rid2", "pw", "pw", Actor.Role.RIDER);

        UserEntry cust = server.validateCredentials("cust2", "pw");
        UserEntry merch = server.validateCredentials("merch2", "pw");
        UserEntry rid = server.validateCredentials("rid2", "pw");

        MenuItem item = new MenuItem("Taco", "Beef", 3.50, merch.uuid, "Main");
        server.addMenuItem(item);

        Order order = new Order();
        order.addItem(item, 1);
        OrderEntry entry = server.createOrder(order, merch.uuid, cust.uuid);

        assertFalse(Order.isValidTransition(Order.Status.DELIVERED, Order.Status.PREPARING));
        assertTrue(server.updateOrderStatus(merch.uuid, entry.orderId, Order.Status.DRIVER_ASSIGNMENT));
        assertTrue(server.acceptDelivery(rid.uuid, entry.orderId));
        assertTrue(server.updateOrderStatus(rid.uuid, entry.orderId, Order.Status.DELIVERED));

        assertThrows(IllegalStateException.class, () ->
                server.updateOrderStatus(merch.uuid, entry.orderId, Order.Status.PREPARING));
        assertThrows(IllegalStateException.class, () ->
                server.updateOrderStatus(cust.uuid, entry.orderId, Order.Status.CANCELLED));
    }

    @Test
    void customLightAndDarkThemesLoadMorselDefaults() {
        ThemeManager.initializeTheme();
        assertTrue(ThemeManager.applyTheme(false, false));
        assertFalse(ThemeManager.isDarkMode());
        assertNotNull(UIManager.getColor("Morsel.sidebarBackground"));
        assertNotNull(UIManager.getColor("Morsel.cardBackground"));

        assertTrue(ThemeManager.applyTheme(true, false));
        assertTrue(ThemeManager.isDarkMode());
        assertNotNull(UIManager.getColor("Morsel.sidebarBackground"));
        assertNotNull(UIManager.getColor("Morsel.status.successBg"));

        // Restore light default after test
        assertTrue(ThemeManager.applyTheme(false, false));
    }

    @Test
    void userStoreSerializesAsNonRedundantArrayAndMigratesLegacyMap() throws Exception {
        Path userStoreFile = tempDir.resolve("userStore.json");
        JsonNode root = new ObjectMapper().readTree(userStoreFile.toFile());
        assertTrue(root.isArray(), "userStore.json should serialize as a JSON array without redundant username keys");
        assertEquals(1, root.size());
        assertEquals("admin", root.get(0).get("username").asText());

        // Write legacy map-keyed userStore.json in a separate temp folder and verify automatic migration
        Path legacyDir = tempDir.resolve("legacy");
        Files.createDirectories(legacyDir);
        Files.writeString(legacyDir.resolve("userStore.json"), """
                {
                  "legacyUser": {
                    "username": "legacyUser",
                    "hashedPassword": "abc",
                    "role": "CUSTOMER",
                    "uuid": 5
                  }
                }
                """);

        Server migratedServer = new Server(legacyDir.toString());
        migratedServer.run();
        assertTrue(migratedServer.getAllUsers().containsKey("legacyUser"));

        JsonNode migratedJson = new ObjectMapper().readTree(legacyDir.resolve("userStore.json").toFile());
        assertTrue(migratedJson.isArray(), "Legacy map userStore.json should auto-migrate to JSON array");
        assertEquals("legacyUser", migratedJson.get(0).get("username").asText());
    }
}
