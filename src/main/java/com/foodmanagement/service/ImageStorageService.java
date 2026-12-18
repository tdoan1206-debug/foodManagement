package com.foodmanagement.service;

import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/** Stores user-selected images outside the installation directory using relative database paths. */
public final class ImageStorageService {
    private static final long MAX_BYTES = 10L * 1024 * 1024;
    private static final String IMAGE_ROOT_PROPERTY = "foodmanagement.imageRoot";
    private final Path root;

    public ImageStorageService() { this(defaultRoot()); }

    public ImageStorageService(Path root) {
        this.root = Objects.requireNonNull(root).toAbsolutePath().normalize();
    }

    public Path root() { return root; }

    public String store(Path source, String kind) throws IOException {
        Objects.requireNonNull(source, "source");
        validate(source);
        if (kind == null || !kind.matches("[A-Za-z0-9_-]+")) throw new IOException("Loại ảnh không hợp lệ.");
        Path directory = root.resolve(kind).normalize();
        if (!directory.startsWith(root)) throw new IOException("Thư mục ảnh không hợp lệ.");
        Files.createDirectories(directory);
        String fileName = UUID.randomUUID() + "." + extension(source.getFileName().toString());
        Files.copy(source, directory.resolve(fileName), StandardCopyOption.COPY_ATTRIBUTES);
        return root.relativize(directory.resolve(fileName)).toString().replace('\\', '/');
    }

    public void validate(Path source) throws IOException {
        Objects.requireNonNull(source, "source");
        String extension = extension(source.getFileName().toString());
        if (!SetOfExtensions.SUPPORTED.contains(extension)) throw new IOException("Định dạng ảnh không được hỗ trợ.");
        if (!Files.isRegularFile(source) || Files.size(source) <= 0 || Files.size(source) > MAX_BYTES)
            throw new IOException("Tệp ảnh không hợp lệ hoặc vượt quá 10 MB.");
        try (InputStream input = Files.newInputStream(source)) {
            Image decoded = new Image(input, 1, 1, true, true);
            if (decoded.isError()) throw new IOException("Không thể đọc tệp ảnh.");
        }
    }

    public Path resolve(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) return null;
        Path resolved = root.resolve(relativePath).normalize();
        return resolved.startsWith(root) ? resolved : null;
    }

    public Image load(String relativePath, String fallbackResource, double width, double height) {
        Path path = resolve(relativePath);
        if (path != null && Files.isRegularFile(path)) {
            try (InputStream input = Files.newInputStream(path)) {
                Image image = new Image(input, width, height, true, true);
                if (!image.isError()) return image;
            } catch (IOException ignored) { }
        }
        try (InputStream input = ImageStorageService.class.getResourceAsStream(fallbackResource)) {
            if (input != null) return new Image(input, width, height, true, true);
        } catch (IOException ignored) { }
        int fallbackWidth = Math.max(1, (int) Math.ceil(width));
        int fallbackHeight = Math.max(1, (int) Math.ceil(height));
        return new WritableImage(fallbackWidth, fallbackHeight);
    }

    private static Path defaultRoot() {
        String configured = System.getProperty(IMAGE_ROOT_PROPERTY);
        if (configured != null && !configured.isBlank()) return Path.of(configured);
        String home = System.getProperty("user.home", ".");
        return Path.of(home, ".foodmanagement", "images");
    }

    private static String extension(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static final class SetOfExtensions {
        private static final java.util.Set<String> SUPPORTED = java.util.Set.of("png", "jpg", "jpeg", "webp");
    }
}
