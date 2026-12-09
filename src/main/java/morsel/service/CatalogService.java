package morsel.service;

import com.fasterxml.jackson.core.type.TypeReference;
import morsel.model.data.MenuItem;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Manages the menu item catalog and menu image persistence.
 */
public class CatalogService {

    private static final long MAX_MENU_IMAGE_SIZE = 8L * 1024 * 1024;

    private final IdGenerator idGenerator;
    private final StorageService<List<MenuItem>> catalogStore;

    public CatalogService(String dataDir, IdGenerator idGenerator) throws IOException {
        this.idGenerator = idGenerator;
        this.catalogStore = new StorageService<>(
                dataDir + "/catalogStore.json",
                new TypeReference<>() {},
                ArrayList::new
        );
        Files.createDirectories(getMenuImageDirectory());
    }

    private Path getMenuImageDirectory() {
        return Path.of("src", "main", "resources", "menu-images").toAbsolutePath().normalize();
    }

    public String saveMenuItemImage(byte[] imageBytes, String originalFileName) throws IOException {
        if (imageBytes == null || imageBytes.length == 0) {
            throw new IOException("No image was selected.");
        }
        if (imageBytes.length > MAX_MENU_IMAGE_SIZE) {
            throw new IOException("Image must be 8 MB or smaller.");
        }
        if (originalFileName == null || originalFileName.isBlank()) {
            throw new IOException("Invalid image filename.");
        }
        String lower = originalFileName.toLowerCase();
        String ext = lower.endsWith(".jpg") || lower.endsWith(".jpeg") ? ".jpg"
                : lower.endsWith(".png") ? ".png"
                : lower.endsWith(".gif") ? ".gif"
                : null;
        if (ext == null) {
            throw new IOException("Only JPG, JPEG, PNG, and GIF images are supported.");
        }
        if (ImageIO.read(new ByteArrayInputStream(imageBytes)) == null) {
            throw new IOException("The selected file is not a valid image.");
        }

        Path imageDir = getMenuImageDirectory();
        Files.createDirectories(imageDir);
        String fileName = UUID.randomUUID() + ext;
        Path dest = imageDir.resolve(fileName).normalize();
        if (!dest.startsWith(imageDir)) {
            throw new IOException("Invalid image destination.");
        }
        Files.write(dest, imageBytes);
        return "menu-images/" + fileName;
    }

    public byte[] getMenuImageBytes(String relativePath) throws IOException {
        if (relativePath == null || relativePath.isBlank()) {
            return null;
        }
        String clean = relativePath.replace("\\", "/");
        if (clean.startsWith("resources/")) {
            clean = clean.substring("resources/".length());
        }
        if (clean.startsWith("menu-images/")) {
            clean = clean.substring("menu-images/".length());
        }
        Path imageDir = getMenuImageDirectory();
        Path path = imageDir.resolve(clean).normalize();
        if (!path.startsWith(imageDir) || !Files.isRegularFile(path)) {
            return null;
        }
        long size = Files.size(path);
        return (size > 0 && size <= MAX_MENU_IMAGE_SIZE) ? Files.readAllBytes(path) : null;
    }

    public synchronized List<MenuItem> getCatalog() throws IOException {
        return catalogStore.readFrom();
    }

    public synchronized List<MenuItem> searchCatalog(String query) throws IOException {
        List<MenuItem> all = catalogStore.readFrom();
        if (query == null || query.isBlank()) {
            return all;
        }
        String q = query.toLowerCase().trim();
        return all.stream()
                .filter(item -> item != null && (
                        (item.getName() != null && item.getName().toLowerCase().contains(q))
                        || (item.getDescription() != null && item.getDescription().toLowerCase().contains(q))
                        || (item.getCategory() != null && item.getCategory().toLowerCase().contains(q))))
                .toList();
    }

    public synchronized void addMenuItem(MenuItem item) throws IOException {
        validateMenuItem(item);
        List<MenuItem> catalog = catalogStore.readFrom();
        String normalizedName = item.getName();
        for (MenuItem existing : catalog) {
            if (existing != null
                    && existing.getMerchantId() == item.getMerchantId()
                    && existing.getName() != null
                    && existing.getName().trim().equalsIgnoreCase(normalizedName)) {
                throw new IllegalArgumentException(
                        "Duplicate menu item: \"" + normalizedName + "\" already exists in your menu.");
            }
        }
        boolean idExists = item.getItemId() > 0 && catalog.stream()
                .anyMatch(existing -> existing != null && existing.getItemId() == item.getItemId());
        if (item.getItemId() <= 0 || idExists) {
            item.setItemId(idGenerator.nextMenuItemId());
        }
        catalog.add(item);
        catalogStore.writeTo(catalog);
    }

    public synchronized boolean updateMenuItemById(long itemId, MenuItem updatedItem) throws IOException {
        validateMenuItem(updatedItem);
        List<MenuItem> catalog = catalogStore.readFrom();
        int targetIndex = -1;
        for (int i = 0; i < catalog.size(); i++) {
            MenuItem existing = catalog.get(i);
            if (existing != null && existing.getItemId() == itemId) {
                targetIndex = i;
                break;
            }
        }
        if (targetIndex < 0) {
            return false;
        }
        String normalizedName = updatedItem.getName();
        for (MenuItem existing : catalog) {
            if (existing != null
                    && existing.getItemId() != itemId
                    && existing.getMerchantId() == updatedItem.getMerchantId()
                    && existing.getName() != null
                    && existing.getName().trim().equalsIgnoreCase(normalizedName)) {
                throw new IllegalArgumentException(
                        "Duplicate menu item: \"" + normalizedName + "\" already exists in your menu.");
            }
        }
        updatedItem.setItemId(itemId);
        catalog.set(targetIndex, updatedItem);
        catalogStore.writeTo(catalog);
        return true;
    }

    public synchronized boolean removeMenuItemById(long itemId) throws IOException {
        List<MenuItem> catalog = catalogStore.readFrom();
        boolean removed = catalog.removeIf(item -> item != null && item.getItemId() == itemId);
        if (removed) {
            catalogStore.writeTo(catalog);
        }
        return removed;
    }

    public synchronized List<MenuItem> getMerchantMenu(long merchantId) throws IOException {
        return catalogStore.readFrom().stream()
                .filter(item -> item != null && item.getMerchantId() == merchantId)
                .toList();
    }

    public synchronized long getMaxMenuItemId() throws IOException {
        return catalogStore.readFrom().stream()
                .filter(item -> item != null)
                .mapToLong(MenuItem::getItemId)
                .max()
                .orElse(0L);
    }

    private void validateMenuItem(MenuItem item) {
        if (item == null) {
            throw new IllegalArgumentException("Menu item cannot be null.");
        }
        if (item.getName() == null || item.getName().isBlank()) {
            throw new IllegalArgumentException("Menu item name cannot be blank.");
        }
        item.setName(item.getName().trim());
        if (item.getDescription() != null) {
            item.setDescription(item.getDescription().trim());
        }
        if (item.getCategory() != null) {
            item.setCategory(item.getCategory().trim());
        }
        InputValidator.validatePrice(item.getPrice());
    }
}
