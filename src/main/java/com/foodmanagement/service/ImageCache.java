package com.foodmanagement.service;

import javafx.scene.image.Image;

import java.util.LinkedHashMap;
import java.util.Map;

/** Small bounded cache for resized JavaFX images; entries are released with the cache. */
public final class ImageCache {
    private final int capacity;
    private final Map<Key, Image> values;

    public ImageCache(int capacity) {
        if (capacity < 1) throw new IllegalArgumentException("capacity must be positive");
        this.capacity = capacity;
        this.values = new LinkedHashMap<>(capacity, .75f, true) {
            @Override protected boolean removeEldestEntry(Map.Entry<Key, Image> eldest) {
                return size() > ImageCache.this.capacity;
            }
        };
    }

    public synchronized Image get(Key key) { return values.get(key); }
    public synchronized void put(Key key, Image image) { values.put(key, image); }
    public synchronized void clear() { values.clear(); }
    public synchronized int size() { return values.size(); }
    public record Key(String path, double width, double height) { }
}
