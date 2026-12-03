package morsel;

import morsel.controller.Server;
import morsel.model.actors.Actor;
import morsel.model.actors.Rider;
import morsel.model.data.MenuItem;
import morsel.model.data.Order;
import morsel.model.data.OrderEntry;
import morsel.model.data.UserEntry;
import morsel.model.exceptions.InvalidCredentialsException;
import morsel.model.exceptions.UserAlreadyExistsException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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
}
