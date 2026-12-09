package morsel;

import morsel.controller.Server;
import morsel.model.actors.Actor;
import morsel.model.data.MenuItem;
import morsel.model.data.Order;
import morsel.model.data.UserEntry;
import morsel.model.exceptions.InvalidCredentialsException;
import morsel.model.exceptions.UserAlreadyExistsException;
import morsel.service.InputValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ValidationAndCatalogTest {

    @TempDir
    Path tempDir;

    private Server server;

    @BeforeEach
    void setUp() throws Exception {
        server = new Server(tempDir.toString());
        server.run();
    }

    // -------------------------------------------------------------------------
    // R2: Price validation & bounds
    // -------------------------------------------------------------------------

    @Test
    void parseAndValidatePriceRejectsInvalidInputsAndAcceptsValidBounds() {
        String[] invalidPrices = {
                "0",
                "0.00",
                "-5",
                "-0.01",
                "1000000.00",
                "11111111111111111111",
                "12.345",
                "10d",
                "10f",
                "1e5",
                "1E5",
                "NaN",
                "Infinity",
                "-Infinity",
                "$10",
                "1,000",
                "+10",
                "",
                "   ",
                null,
                "\uFF12", // fullwidth '２'
                "\u0662", // Arabic-Indic '٢'
                ".",
                "10."
        };
        for (String raw : invalidPrices) {
            assertThrows(IllegalArgumentException.class,
                    () -> InputValidator.parseAndValidatePrice(raw),
                    "Expected rejection for raw price: " + raw);
        }

        assertEquals(new BigDecimal("0.01"), InputValidator.parseAndValidatePrice("0.01"));
        assertEquals(new BigDecimal("1.00"), InputValidator.parseAndValidatePrice("1"));
        assertEquals(new BigDecimal("0.50"), InputValidator.parseAndValidatePrice(".5"));
        assertEquals(new BigDecimal("9.99"), InputValidator.parseAndValidatePrice(" 9.99 "));
        assertEquals(new BigDecimal("999999.99"), InputValidator.parseAndValidatePrice("999999.99"));
    }

    @Test
    void validateDoublePriceAndServerMenuCrudEnforceBoundsAndPrecision() throws Exception {
        double[] invalidDoubles = {
                0.0,
                -5.0,
                1000000.00,
                1e20,
                12.345,
                Double.NaN,
                Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY
        };
        for (double bad : invalidDoubles) {
            assertThrows(IllegalArgumentException.class,
                    () -> InputValidator.validatePrice(bad),
                    "Expected validatePrice rejection for: " + bad);
            MenuItem badItem = new MenuItem("Item_" + bad, "Desc", bad, 10L, "Main");
            assertThrows(IllegalArgumentException.class,
                    () -> server.addMenuItem(badItem),
                    "Expected Server.addMenuItem rejection for price: " + bad);
        }

        assertDoesNotThrow(() -> InputValidator.validatePrice(0.01));
        assertDoesNotThrow(() -> InputValidator.validatePrice(1.0));
        assertDoesNotThrow(() -> InputValidator.validatePrice(0.5));
        assertDoesNotThrow(() -> InputValidator.validatePrice(9.99));
        assertDoesNotThrow(() -> InputValidator.validatePrice(999999.99));

        MenuItem minItem = new MenuItem("Penny Mint", "Tiny mint", 0.01, 10L, "Candy");
        MenuItem maxItem = new MenuItem("Royal Feast", "Grand platter", 999999.99, 10L, "Special");
        server.addMenuItem(minItem);
        server.addMenuItem(maxItem);

        // Invalid price on update must reject and preserve original item price
        for (double bad : invalidDoubles) {
            MenuItem badUpdate = new MenuItem("Penny Mint", "Updated", bad, 10L, "Candy");
            assertThrows(IllegalArgumentException.class,
                    () -> server.updateMenuItemById(minItem.getItemId(), badUpdate),
                    "Expected Server.updateMenuItemById rejection for price: " + bad);
        }

        MenuItem validUpdate = new MenuItem("Penny Mint", "Updated", 1.50, 10L, "Candy");
        assertTrue(server.updateMenuItemById(minItem.getItemId(), validUpdate));

        List<MenuItem> menu = server.getMerchantMenu(10L);
        assertEquals(2, menu.size());
        MenuItem reloadedMint = menu.stream()
                .filter(i -> i.getItemId() == minItem.getItemId())
                .findFirst()
                .orElseThrow();
        assertEquals(1.50, reloadedMint.getPrice(), 0.0001);
    }

    // -------------------------------------------------------------------------
    // R2: Quantity validation
    // -------------------------------------------------------------------------

    @Test
    void parseAndValidateQuantityRejectsNonNumericUnicodeAndOutOfBounds() {
        String[] invalidQuantities = {
                null,
                "",
                "   ",
                "0",
                "-1",
                "100",
                "1.5",
                "abc",
                "\uD83C\uDF54", // burger emoji 🍔
                "\u00B2",       // superscript ²
                "\uFF12",       // fullwidth ２
                "\u0662",       // Arabic-Indic ٢
                "\u0968",       // Devanagari २
                "+2",
                "999999999999999"
        };
        for (String raw : invalidQuantities) {
            assertThrows(IllegalArgumentException.class,
                    () -> InputValidator.parseAndValidateQuantity(raw),
                    "Expected quantity rejection for: " + raw);
        }

        assertEquals(1, InputValidator.parseAndValidateQuantity("1"));
        assertEquals(3, InputValidator.parseAndValidateQuantity(" 3 "));
        assertEquals(99, InputValidator.parseAndValidateQuantity("99"));
    }

    // -------------------------------------------------------------------------
    // R2: Exact BigDecimal order math & overflow safety
    // -------------------------------------------------------------------------

    @Test
    void orderMathUsesExactBigDecimalWithoutDroppedCentsOrOverflow() {
        MenuItem maxItem = new MenuItem("Luxury Set", "Caviar", 999999.99, 1L, "Fine");
        maxItem.setItemId(1L);
        MenuItem pennyItem = new MenuItem("Sauce", "Extra", 0.01, 1L, "Sides");
        pennyItem.setItemId(2L);

        Order highValueOrder = new Order();
        highValueOrder.addItem(maxItem, 99);
        highValueOrder.addItem(pennyItem, 1);

        assertEquals(new BigDecimal("98999999.01"), highValueOrder.items.get(0).subtotalDecimal());
        assertEquals(new BigDecimal("0.01"), highValueOrder.items.get(1).subtotalDecimal());
        assertEquals(new BigDecimal("98999999.02"), highValueOrder.recalculateTotalDecimal());

        MenuItem mediumItem = new MenuItem("Side Dish", "Truffle", 99.00, 1L, "Sides");
        mediumItem.setItemId(3L);
        Order sumOrder = new Order();
        sumOrder.addItem(maxItem, 1);
        sumOrder.addItem(mediumItem, 1);
        assertEquals(new BigDecimal("1000098.99"), sumOrder.recalculateTotalDecimal());

        // Integer.MAX_VALUE overflow protection in Order.addItem
        MenuItem cheapItem = new MenuItem("Water", "Still", 1.00, 1L, "Drinks");
        cheapItem.setItemId(4L);
        Order overflowOrder = new Order();
        overflowOrder.addItem(cheapItem, Integer.MAX_VALUE - 5);
        overflowOrder.addItem(cheapItem, 10);
        assertEquals(1, overflowOrder.items.size());
        assertEquals(Integer.MAX_VALUE, overflowOrder.items.get(0).quantity);
        assertTrue(overflowOrder.items.get(0).quantity > 0);
    }

    // -------------------------------------------------------------------------
    // R3: Duplicate merchant listing blocking & trimming
    // -------------------------------------------------------------------------

    @Test
    void catalogBlocksDuplicateNamesPerMerchantAllowsCrossMerchantAndTrimsFields() throws Exception {
        long merchantA = 101L;
        long merchantB = 202L;

        MenuItem burgerA = new MenuItem("Burger", "Chargrilled beef", 9.99, merchantA, "Main");
        server.addMenuItem(burgerA);

        // Same merchant, exact or trimmed/case-variant duplicate -> rejected
        assertThrows(IllegalArgumentException.class, () ->
                server.addMenuItem(new MenuItem("Burger", "Another", 10.99, merchantA, "Main")));
        assertThrows(IllegalArgumentException.class, () ->
                server.addMenuItem(new MenuItem(" burger ", "Another", 10.99, merchantA, "Main")));
        assertThrows(IllegalArgumentException.class, () ->
                server.addMenuItem(new MenuItem("BURGER", "Another", 10.99, merchantA, "Main")));

        // Different merchant with the same name -> allowed
        MenuItem burgerB = new MenuItem("Burger", "Smash patty", 11.50, merchantB, "Main");
        assertDoesNotThrow(() -> server.addMenuItem(burgerB));

        // Merchant A editing own item (including changing case) -> allowed
        MenuItem updatedBurgerA = new MenuItem("burger", "Double beef", 12.25, merchantA, "Grill");
        assertTrue(server.updateMenuItemById(burgerA.getItemId(), updatedBurgerA));

        // Merchant A adds Fries, then tries to rename Fries to "burger" -> rejected
        MenuItem friesA = new MenuItem("Fries", "Salted", 3.50, merchantA, "Sides");
        server.addMenuItem(friesA);
        MenuItem renameConflict = new MenuItem("  BURGER ", "Salted", 3.50, merchantA, "Sides");
        assertThrows(IllegalArgumentException.class, () ->
                server.updateMenuItemById(friesA.getItemId(), renameConflict));

        // Verify Fries stayed intact after rejected rename
        List<MenuItem> menuA = server.getMerchantMenu(merchantA);
        assertEquals(2, menuA.size());
        assertTrue(menuA.stream().anyMatch(i -> i.getItemId() == friesA.getItemId() && "Fries".equals(i.getName())));

        // Verify trimming of name, description, and category on add and update
        MenuItem untrimmed = new MenuItem("  Taco  ", "  Crispy beef  ", 4.75, merchantA, "  Mexican  ");
        server.addMenuItem(untrimmed);
        MenuItem storedTaco = server.getMerchantMenu(merchantA).stream()
                .filter(i -> i.getItemId() == untrimmed.getItemId())
                .findFirst()
                .orElseThrow();
        assertEquals("Taco", storedTaco.getName());
        assertEquals("Crispy beef", storedTaco.getDescription());
        assertEquals("Mexican", storedTaco.getCategory());
    }

    // -------------------------------------------------------------------------
    // R3: ASCII password enforcement & username trimming
    // -------------------------------------------------------------------------

    @Test
    void enforcesAsciiPrintablePasswordsAndTrimsUsernames() throws Exception {
        // Direct predicate checks
        assertFalse(InputValidator.isAsciiPrintablePassword((String) null));
        assertFalse(InputValidator.isAsciiPrintablePassword(""));
        assertFalse(InputValidator.isAsciiPrintablePassword("pass\uD83D\uDD25")); // pass🔥
        assertFalse(InputValidator.isAsciiPrintablePassword("pass\n1"));
        assertFalse(InputValidator.isAsciiPrintablePassword("pass\u007F"));
        assertTrue(InputValidator.isAsciiPrintablePassword("   "));
        assertTrue(InputValidator.isAsciiPrintablePassword("admin123"));
        assertTrue(InputValidator.isAsciiPrintablePassword("P@ssw0rd!_#9".toCharArray()));
        assertFalse(InputValidator.isAsciiPrintablePassword("pass\u2122".toCharArray())); // ™

        // Registration accepts valid ASCII printable passwords
        assertDoesNotThrow(() ->
                server.registerCredentials(" ascii_user ", "P@ssw0rd!_#9", "P@ssw0rd!_#9", Actor.Role.CUSTOMER));
        UserEntry created = server.validateCredentials("ascii_user", "P@ssw0rd!_#9");
        assertEquals("ascii_user", created.username);

        // Registering with untrimmed duplicate conflicts after trim
        assertThrows(UserAlreadyExistsException.class, () ->
                server.registerCredentials("ascii_user", "admin123", "admin123", Actor.Role.CUSTOMER));

        // Reject Unicode/control/empty/blank passwords on registration and password update
        String[] invalidPasswords = {
                "pass\uD83D\uDD25", // pass🔥
                "p\u00E1ssword",    // pássword
                "\u5BC6\u7801123",  // 密码123
                "pass\u2122",       // pass™
                "pass\u20AC",       // pass€
                "pass\n1",
                "pass\t1",
                "",
                "   ",
                null
        };
        for (String badPass : invalidPasswords) {
            assertThrows(IllegalArgumentException.class,
                    () -> server.registerCredentials("bad_user", badPass, badPass, Actor.Role.CUSTOMER),
                    "Expected registration rejection for password: " + badPass);
            assertThrows(IllegalArgumentException.class,
                    () -> server.updatePassword("ascii_user", "P@ssw0rd!_#9", badPass, badPass),
                    "Expected updatePassword rejection for password: " + badPass);
        }

        // Original password remains valid after failed update attempts
        assertNotNull(server.validateCredentials("ascii_user", "P@ssw0rd!_#9"));
        assertThrows(InvalidCredentialsException.class,
                () -> server.validateCredentials("ascii_user", "wrongpass"));

        // Valid ASCII password update succeeds
        assertDoesNotThrow(() ->
                server.updatePassword("ascii_user", "P@ssw0rd!_#9", "admin123", "admin123"));
        assertNotNull(server.validateCredentials("ascii_user", "admin123"));

        // Username trim on updateUsername: "alice" -> " alice " succeeds cleanly as a no-op
        server.registerCredentials("alice", "pass123", "pass123", Actor.Role.CUSTOMER);
        assertDoesNotThrow(() -> server.updateUsername("alice", " alice "));
        assertNotNull(server.validateCredentials("alice", "pass123"));
    }
}
