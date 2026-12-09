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
import morsel.model.exceptions.EmptyCartException;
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

    @Test
    void rejectDeliveryWorksForPooledAndAssignedOrdersAndSkipsRejectingRider() throws Exception {
        server.registerCredentials("c1", "pw", "pw", Actor.Role.CUSTOMER);
        server.registerCredentials("m1", "pw", "pw", Actor.Role.MERCHANT);
        server.registerCredentials("r1", "pw", "pw", Actor.Role.RIDER);
        server.registerCredentials("r2", "pw", "pw", Actor.Role.RIDER);

        UserEntry cust = server.validateCredentials("c1", "pw");
        UserEntry merch = server.validateCredentials("m1", "pw");
        UserEntry r1 = server.validateCredentials("r1", "pw");
        UserEntry r2 = server.validateCredentials("r2", "pw");

        MenuItem item = new MenuItem("Pizza", "Cheese", 11.00, merch.uuid, "Main");
        server.addMenuItem(item);

        // Pooled order (no rider online at assignment time)
        Order pooledOrder = new Order();
        pooledOrder.addItem(item, 1);
        OrderEntry pooled = server.createOrder(pooledOrder, merch.uuid, cust.uuid);
        assertTrue(server.updateOrderStatus(merch.uuid, pooled.orderId, Order.Status.DRIVER_ASSIGNMENT));
        assertFalse(server.assignActiveRider(pooled.orderId));

        // Rider 1 sees pooled order and rejects it; Rider 1 no longer sees it, Rider 2 still sees it
        assertEquals(1, server.getAvailableDeliveriesForRider(r1.uuid).size());
        assertTrue(server.rejectDelivery(r1.uuid, pooled.orderId));
        assertTrue(server.getAvailableDeliveriesForRider(r1.uuid).isEmpty());
        assertEquals(1, server.getAvailableDeliveriesForRider(r2.uuid).size());

        // Rider 1 goes online; assignActiveRider skips Rider 1 (who rejected it) and leaves unassigned when no other rider is online
        Rider rider1 = new Rider(r1.uuid);
        rider1.setUsername(r1.username);
        server.updateRiderAvailability(rider1, true);
        assertFalse(server.assignActiveRider(pooled.orderId));

        // Rider 2 goes online; assignActiveRider assigns to Rider 2
        Rider rider2 = new Rider(r2.uuid);
        rider2.setUsername(r2.username);
        server.updateRiderAvailability(rider2, true);
        assertTrue(server.assignActiveRider(pooled.orderId));
        assertEquals(1, server.getAvailableDeliveriesForRider(r2.uuid).size());
        assertTrue(server.getAvailableDeliveriesForRider(r1.uuid).isEmpty());

        // Rider 1 cannot steal an order specifically assigned to Rider 2
        assertFalse(server.acceptDelivery(r1.uuid, pooled.orderId));

        // Rider 2 rejects; no other eligible active rider remains -> unassigned (-1)
        assertTrue(server.rejectDelivery(r2.uuid, pooled.orderId));
        assertTrue(server.getAvailableDeliveriesForRider(r2.uuid).isEmpty());
    }

    @Test
    void riderGoingOfflineReleasesAssignedOrderAndLoadBalancingWorks() throws Exception {
        server.registerCredentials("c2", "pw", "pw", Actor.Role.CUSTOMER);
        server.registerCredentials("m2", "pw", "pw", Actor.Role.MERCHANT);
        server.registerCredentials("ra", "pw", "pw", Actor.Role.RIDER);
        server.registerCredentials("rb", "pw", "pw", Actor.Role.RIDER);

        UserEntry cust = server.validateCredentials("c2", "pw");
        UserEntry merch = server.validateCredentials("m2", "pw");
        UserEntry ra = server.validateCredentials("ra", "pw");
        UserEntry rb = server.validateCredentials("rb", "pw");

        MenuItem item = new MenuItem("Sushi", "Salmon", 15.00, merch.uuid, "Main");
        server.addMenuItem(item);

        Rider riderA = new Rider(ra.uuid);
        Rider riderB = new Rider(rb.uuid);
        server.updateRiderAvailability(riderA, true);

        Order o1 = new Order();
        o1.addItem(item, 1);
        OrderEntry e1 = server.createOrder(o1, merch.uuid, cust.uuid);
        assertTrue(server.updateOrderStatus(merch.uuid, e1.orderId, Order.Status.DRIVER_ASSIGNMENT));
        assertTrue(server.assignActiveRider(e1.orderId));
        assertEquals(1, server.getAvailableDeliveriesForRider(ra.uuid).size());

        // Rider A goes offline before accepting -> order returns to pool so Rider B can see & accept it
        server.updateRiderAvailability(riderA, false);
        assertEquals(1, server.getAvailableDeliveriesForRider(rb.uuid).size());

        // Both riders online: Rider B accepts o1, so next order load-balances to Rider A
        server.updateRiderAvailability(riderB, true);
        assertTrue(server.acceptDelivery(rb.uuid, e1.orderId));
        server.updateRiderAvailability(riderA, true);

        Order o2 = new Order();
        o2.addItem(item, 2);
        OrderEntry e2 = server.createOrder(o2, merch.uuid, cust.uuid);
        assertTrue(server.updateOrderStatus(merch.uuid, e2.orderId, Order.Status.DRIVER_ASSIGNMENT));
        assertTrue(server.assignActiveRider(e2.orderId));
        assertEquals(1, server.getAvailableDeliveriesForRider(ra.uuid).size());
        assertTrue(server.getAvailableDeliveriesForRider(rb.uuid).isEmpty());
    }

    @Test
    void enforcesRoleTransitionAuthorizationEmptyOrderAndInvalidMenuValidation() throws Exception {
        server.registerCredentials("c3", "pw", "pw", Actor.Role.CUSTOMER);
        server.registerCredentials("m3", "pw", "pw", Actor.Role.MERCHANT);
        server.registerCredentials("r3", "pw", "pw", Actor.Role.RIDER);

        UserEntry cust = server.validateCredentials("c3", "pw");
        UserEntry merch = server.validateCredentials("m3", "pw");
        UserEntry rid = server.validateCredentials("r3", "pw");

        assertThrows(EmptyCartException.class, () -> server.createOrder(new Order(), merch.uuid, cust.uuid));
        assertThrows(IllegalArgumentException.class, () -> server.addMenuItem(new MenuItem("", "Desc", 5.0, merch.uuid, "Cat")));
        assertThrows(IllegalArgumentException.class, () -> server.addMenuItem(new MenuItem("Bad", "Desc", 0.0, merch.uuid, "Cat")));

        MenuItem item = new MenuItem("Curry", "Mild", 10.0, merch.uuid, "Main");
        server.addMenuItem(item);
        Order order = new Order();
        order.addItem(item, 1);
        OrderEntry entry = server.createOrder(order, merch.uuid, cust.uuid);

        // -1 must never match unassigned riderId == -1
        assertTrue(server.getManagedOrders(-1L).isEmpty());
        assertThrows(IllegalStateException.class, () -> server.updateOrderStatus(-1L, entry.orderId, Order.Status.CANCELLED));

        // Customer cannot move order to PREPARING or DELIVERED
        assertThrows(IllegalStateException.class, () -> server.updateOrderStatus(cust.uuid, entry.orderId, Order.Status.PREPARING));
        assertTrue(server.updateOrderStatus(merch.uuid, entry.orderId, Order.Status.DRIVER_ASSIGNMENT));
        assertTrue(server.acceptDelivery(rid.uuid, entry.orderId));

        // Merchant cannot mark order DELIVERED; Rider cannot mark order RECEIVED
        assertThrows(IllegalStateException.class, () -> server.updateOrderStatus(merch.uuid, entry.orderId, Order.Status.DELIVERED));
        assertTrue(server.updateOrderStatus(rid.uuid, entry.orderId, Order.Status.DELIVERED));
        assertThrows(IllegalStateException.class, () -> server.updateOrderStatus(rid.uuid, entry.orderId, Order.Status.RECEIVED));
    }

    @Test
    void reconcilesStaleIdGeneratorAndSyncsActiveRiderOnUsernameUpdateAndDelete() throws Exception {
        Path staleDir = tempDir.resolve("stale");
        Files.createDirectories(staleDir);
        Files.writeString(staleDir.resolve("userStore.json"), """
                [
                  { "username": "a", "hashedPassword": "abc", "role": "ADMIN", "uuid": 1 },
                  { "username": "rider7", "hashedPassword": "abc", "role": "RIDER", "uuid": 7 }
                ]
                """);
        Files.writeString(staleDir.resolve("sharedState.json"), """
                { "uuid": 6, "oid": 0, "mid": 1 }
                """);

        Server reconciled = new Server(staleDir.toString());
        reconciled.run();

        reconciled.registerCredentials("newcust", "pw", "pw", Actor.Role.CUSTOMER);
        UserEntry newCust = reconciled.validateCredentials("newcust", "pw");
        assertTrue(newCust.uuid >= 8, "Expected new UUID >= 8 to avoid colliding with existing uuid=7, got " + newCust.uuid);

        reconciled.registerCredentials("riderA", "pw", "pw", Actor.Role.RIDER);
        UserEntry ra = reconciled.validateCredentials("riderA", "pw");
        Rider rider = new Rider(ra.uuid);
        rider.setUsername(ra.username);
        reconciled.updateRiderAvailability(rider, true);

        reconciled.updateUsername("riderA", "riderRenamed");
        assertEquals("riderRenamed", reconciled.getActiveRiders().get(0).getUsername());

        reconciled.deleteCredentials("riderRenamed", "pw");
        assertTrue(reconciled.getActiveRiders().isEmpty());
    }
}
