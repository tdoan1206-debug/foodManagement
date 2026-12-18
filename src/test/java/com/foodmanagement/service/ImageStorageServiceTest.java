package com.foodmanagement.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ImageStorageServiceTest {
    @TempDir Path directory;

    @Test
    void storesValidPngWithRelativeUniquePath() throws Exception {
        Path source = image("dish.png", "png");
        ImageStorageService service = new ImageStorageService(directory.resolve("managed"));
        String first = service.store(source, "foods");
        String second = service.store(source, "foods");
        assertEquals("foods/" + Path.of(first).getFileName(), first);
        assertNotEquals(first, second);
        assertTrue(Files.isRegularFile(service.resolve(first)));
        assertFalse(first.contains(":") || first.startsWith("/"));
    }

    @Test
    void rejectsUnsupportedMissingAndCorruptFiles() throws Exception {
        ImageStorageService service = new ImageStorageService(directory.resolve("managed"));
        Path text = Files.writeString(directory.resolve("dish.txt"), "not an image");
        assertThrows(Exception.class, () -> service.store(text, "foods"));
        assertThrows(Exception.class, () -> service.store(directory.resolve("missing.png"), "foods"));
        Path corrupt = Files.writeString(directory.resolve("corrupt.png"), "not png");
        assertThrows(Exception.class, () -> service.store(corrupt, "foods"));
    }

    @Test
    void resolvesOnlyRelativePathsAndCacheIsBounded() {
        ImageCache cache = new ImageCache(2);
        ImageCache.Key a = new ImageCache.Key("a", 10, 10);
        ImageCache.Key b = new ImageCache.Key("b", 10, 10);
        ImageCache.Key c = new ImageCache.Key("c", 10, 10);
        cache.put(a, null);
        cache.put(b, null);
        cache.put(c, null);
        assertEquals(2, cache.size());
        ImageStorageService service = new ImageStorageService(directory.resolve("managed"));
        assertNull(service.resolve(null));
        assertNull(service.resolve("../outside.png"));
    }

    @Test
    void loaderFallsBackForNullAndMissingPath() {
        ImageLoader loader = new ImageLoader(new ImageStorageService(directory.resolve("managed")));
        assertNotNull(loader.loadFood(null, 24, 24));
        assertNotNull(loader.loadCategory("missing.png", 24, 24));
    }

    private Path image(String name, String format) throws Exception {
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        Path target = directory.resolve(name);
        ImageIO.write(image, format, target.toFile());
        return target;
    }
}
