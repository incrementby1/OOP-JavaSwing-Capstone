package morsel.view;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Utility for copying, scaling, and caching MenuItem thumbnail images with a fallback placeholder.
 */
public final class ImageUtils {

    public static final int DEFAULT_THUMB_SIZE = 48;
    private static final Path DEFAULT_RUNTIME_IMAGES_DIR = Path.of("runtimeData", "images");
    private static final Map<String, ImageIcon> THUMBNAIL_CACHE = new ConcurrentHashMap<>();

    private ImageUtils() {
    }

    /**
     * Copies an image file into runtimeData/images/ with a unique filename and returns its relative path.
     */
    public static String copyToRuntimeImages(File sourceFile) throws IOException {
        return copyToDirectory(sourceFile, DEFAULT_RUNTIME_IMAGES_DIR);
    }

    /**
     * Copies an image file into the target directory with a unique filename.
     */
    public static String copyToDirectory(File sourceFile, Path targetDir) throws IOException {
        if (sourceFile == null || !sourceFile.isFile()) {
            throw new IOException("Selected image file does not exist.");
        }
        String ext = extractSupportedExtension(sourceFile.getName());
        if (ext == null) {
            throw new IOException("Only JPG, JPEG, PNG, and GIF images are supported.");
        }
        Files.createDirectories(targetDir);
        String filename = UUID.randomUUID() + ext;
        Path dest = targetDir.resolve(filename);
        Files.copy(sourceFile.toPath(), dest, StandardCopyOption.REPLACE_EXISTING);
        return targetDir.toString().replace("\\", "/") + "/" + filename;
    }

    /**
     * Loads and scales a thumbnail icon for the given path, returning a fallback placeholder if missing.
     */
    public static ImageIcon loadThumbnail(String imagePath, int width, int height) {
        if (width <= 0) {
            width = DEFAULT_THUMB_SIZE;
        }
        if (height <= 0) {
            height = DEFAULT_THUMB_SIZE;
        }
        if (imagePath == null || imagePath.isBlank()) {
            return getPlaceholderIcon(width, height);
        }

        String cacheKey = imagePath + "@" + width + "x" + height;
        ImageIcon cached = THUMBNAIL_CACHE.get(cacheKey);
        if (cached != null) {
            return cached;
        }

        BufferedImage source = readBufferedImage(imagePath);
        if (source == null) {
            return getPlaceholderIcon(width, height);
        }

        ImageIcon scaled = new ImageIcon(scaleImage(source, width, height));
        THUMBNAIL_CACHE.put(cacheKey, scaled);
        return scaled;
    }

    /**
     * Loads a square 48x48 thumbnail or placeholder icon.
     */
    public static ImageIcon loadThumbnail(String imagePath) {
        return loadThumbnail(imagePath, DEFAULT_THUMB_SIZE, DEFAULT_THUMB_SIZE);
    }

    /**
     * Returns a cached, rounded food placeholder icon when a menu item has no image.
     */
    public static ImageIcon getPlaceholderIcon(int width, int height) {
        String key = "__placeholder__@" + width + "x" + height;
        return THUMBNAIL_CACHE.computeIfAbsent(key, k -> new ImageIcon(createPlaceholderImage(width, height)));
    }

    /**
     * Clears the in-memory thumbnail cache (mainly useful for tests).
     */
    public static void clearCache() {
        THUMBNAIL_CACHE.clear();
    }

    private static BufferedImage readBufferedImage(String imagePath) {
        try {
            String normalized = imagePath.replace("\\", "/").trim();
            while (normalized.startsWith("/")) {
                normalized = normalized.substring(1);
            }

            Path directPath = Path.of(normalized).toAbsolutePath().normalize();
            if (Files.isRegularFile(directPath)) {
                return ImageIO.read(directPath.toFile());
            }

            String resourceRel = stripResourcePrefixes(normalized);
            Path srcResourcePath = Path.of("src", "main", "resources").resolve(resourceRel).normalize();
            if (Files.isRegularFile(srcResourcePath)) {
                return ImageIO.read(srcResourcePath.toFile());
            }

            Path runtimePath = DEFAULT_RUNTIME_IMAGES_DIR.resolve(resourceRel).normalize();
            if (Files.isRegularFile(runtimePath)) {
                return ImageIO.read(runtimePath.toFile());
            }

            URL classpathUrl = ImageUtils.class.getResource("/" + resourceRel);
            if (classpathUrl != null) {
                return ImageIO.read(classpathUrl);
            }
        } catch (IOException ignored) {
        }
        return null;
    }

    private static String stripResourcePrefixes(String path) {
        if (path.startsWith("src/main/resources/")) {
            return path.substring("src/main/resources/".length());
        }
        if (path.startsWith("resources/")) {
            return path.substring("resources/".length());
        }
        return path;
    }

    private static String extractSupportedExtension(String filename) {
        if (filename == null) {
            return null;
        }
        String lower = filename.toLowerCase();
        if (lower.endsWith(".png")) {
            return ".png";
        }
        if (lower.endsWith(".jpg")) {
            return ".jpg";
        }
        if (lower.endsWith(".jpeg")) {
            return ".jpeg";
        }
        if (lower.endsWith(".gif")) {
            return ".gif";
        }
        return null;
    }

    private static BufferedImage scaleImage(BufferedImage source, int targetW, int targetH) {
        BufferedImage canvas = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = canvas.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setClip(new RoundRectangle2D.Float(0, 0, targetW, targetH, 10, 10));

        double scale = Math.max((double) targetW / source.getWidth(), (double) targetH / source.getHeight());
        int drawW = (int) Math.round(source.getWidth() * scale);
        int drawH = (int) Math.round(source.getHeight() * scale);
        int x = (targetW - drawW) / 2;
        int y = (targetH - drawH) / 2;
        g2.drawImage(source, x, y, drawW, drawH, null);
        g2.dispose();
        return canvas;
    }

    private static BufferedImage createPlaceholderImage(int width, int height) {
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        g2.setColor(new Color(0xF4, 0xD5, 0xC5));
        g2.fill(new RoundRectangle2D.Float(0, 0, width, height, 10, 10));

        g2.setColor(new Color(0xD9, 0x82, 0x65));
        g2.setStroke(new BasicStroke(Math.max(1.5f, width / 24f)));
        int inset = Math.max(8, width / 4);
        g2.drawOval(inset, inset, width - inset * 2, height - inset * 2);

        int inner = Math.max(12, width / 3);
        g2.fillOval(inner, inner, Math.max(4, width - inner * 2), Math.max(4, height - inner * 2));
        g2.dispose();
        return img;
    }
}
