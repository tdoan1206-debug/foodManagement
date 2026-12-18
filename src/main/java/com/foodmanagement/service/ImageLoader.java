package com.foodmanagement.service;

import javafx.scene.image.Image;

/** Loads local/resource images with a bounded cache and deterministic fallbacks. */
public final class ImageLoader {
    public static final String DEFAULT_FOOD = "/images/foodmanagement-icon.png";
    public static final String FOOD_1_COM_GA_NUONG = "/images/foods/food-1-com-ga-nuong.jpg";
    public static final String FOOD_2_COM_SUON_BI_CHA = "/images/foods/food-2-com-suon-bi-cha.jpg";
    public static final String FOOD_3_PHO_BO = "/images/foods/food-3-pho-bo.jpg";
    public static final String FOOD_4_BUN_CHA_HA_NOI = "/images/foods/food-4-bun-cha-ha-noi.jpg";
    public static final String FOOD_5_MI_XAO_HAI_SAN = "/images/foods/food-5-mi-xao-hai-san.jpg";
    public static final String FOOD_6_COM_CHIEN_DUONG_CHAU = "/images/foods/food-6-com-chien-duong-chau.jpg";
    public static final String FOOD_7_BO_LUC_LAC = "/images/foods/food-7-bo-luc-lac.jpg";
    public static final String FOOD_8_BUN_BO_HUE = "/images/foods/food-8-bun-bo-hue.jpg";
    public static final String FOOD_9_GOI_CUON_TOM_THIT = "/images/foods/food-9-goi-cuon-tom-thit.jpg";
    public static final String FOOD_11_CHA_GIO = "/images/foods/food-11-cha-gio.jpg";
    public static final String FOOD_10_KHOAI_TAY_CHIEN = "/images/foods/food-10-khoai-tay-chien.jpg";
    public static final String FOOD_12_SALAD_RAU_TRON = "/images/foods/food-12-salad-rau-tron.jpg";
    public static final String FOOD_14_CA_PHE_SUA_DA = "/images/foods/food-14-ca-phe-sua-da.jpg";
    public static final String FOOD_15_NUOC_EP_CAM = "/images/foods/food-15-nuoc-ep-cam";
    public static final String FOOD_16_TRA_TAC = "/images/foods/food-16-tra-tac.jpg";
    public static final String FOOD_17_NUOC_SUOI = "/images/foods/food-17-nuoc-suoi.png";
    public static final String FOOD_19_BANH_FLAN = "/images/foods/food-19-banh-flan.png";
    public static final String FOOD_20_CHE_KHUC_BACH = "/images/foods/food-20-che-khuc-bach.jpg";
    public static final String FOOD_21_RAU_CAU_DUA = "/images/foods/food-21-rau-cau-dua.jpg";
    public static final String FOOD_22_DAU_HU_SOT_NAM = "/images/foods/food-22-dau-hu-sot-nam.jpg";
    public static final String FOOD_23_COM_CHIEN_RAU_CU = "/images/foods/food-23-com-chien-rau-cu.jpg";
    public static final String FOOD_24_BUN_XAO_CHAY = "/images/foods/food-24-bun-xao-chay.jpg";
    public static final String DEFAULT_CATEGORY = "/images/foodmanagement-icon.png";
    public static final String CATEGORY_1_MON_CHINH = "/images/categories/category-1-mon-chinh.jpg";
    public static final String CATEGORY_2_MON_AN_NHE = "/images/categories/category-2-mon-an-nhe.jpg";
    public static final String CATEGORY_3_DO_UONG = "/images/categories/category-3-do-uong.jpg";
    public static final String CATEGORY_4_TRANG_MIENG = "/images/categories/category-4-trang-mieng.jpg";
    public static final String CATEGORY_5_MON_CHAY = "/images/categories/category-5-mon-chay.jpg";
    private final ImageStorageService storage;
    private final ImageCache cache;

    public ImageLoader(ImageStorageService storage) {
        this(storage, new ImageCache(64));
    }

    public ImageLoader(ImageStorageService storage, ImageCache cache) {
        this.storage = storage;
        this.cache = cache;
    }

    public Image loadFood(String path, double width, double height) {
        return load(path, DEFAULT_FOOD, width, height);
    }

    public Image loadFood(long foodId, String path, double width, double height) {
        String fallback = switch ((int) foodId) {
            case 1 -> FOOD_1_COM_GA_NUONG;
            case 2 -> FOOD_2_COM_SUON_BI_CHA;
            case 3 -> FOOD_3_PHO_BO;
            case 4 -> FOOD_4_BUN_CHA_HA_NOI;
            case 5 -> FOOD_5_MI_XAO_HAI_SAN;
            case 6 -> FOOD_6_COM_CHIEN_DUONG_CHAU;
            case 7 -> FOOD_7_BO_LUC_LAC;
            case 8 -> FOOD_8_BUN_BO_HUE;
            case 9 -> FOOD_9_GOI_CUON_TOM_THIT;
            case 10 -> FOOD_10_KHOAI_TAY_CHIEN;
            case 11 -> FOOD_11_CHA_GIO;
            case 12 -> FOOD_12_SALAD_RAU_TRON;
            case 14 -> FOOD_14_CA_PHE_SUA_DA;
            case 15 -> FOOD_15_NUOC_EP_CAM;
            case 16 -> FOOD_16_TRA_TAC;
            case 17 -> FOOD_17_NUOC_SUOI;
            case 19 -> FOOD_19_BANH_FLAN;
            case 20 -> FOOD_20_CHE_KHUC_BACH;
            case 21 -> FOOD_21_RAU_CAU_DUA;
            case 22 -> FOOD_22_DAU_HU_SOT_NAM;
            case 23 -> FOOD_23_COM_CHIEN_RAU_CU;
            case 24 -> FOOD_24_BUN_XAO_CHAY;
            default -> DEFAULT_FOOD;
        };
        return load(path, fallback, width, height);
    }

    public Image loadCategory(String path, double width, double height) {
        return load(path, DEFAULT_CATEGORY, width, height);
    }

    public Image loadCategory(long categoryId, String path, double width, double height) {
        String fallback = switch ((int) categoryId) {
            case 1 -> CATEGORY_1_MON_CHINH;
            case 2 -> CATEGORY_2_MON_AN_NHE;
            case 3 -> CATEGORY_3_DO_UONG;
            case 4 -> CATEGORY_4_TRANG_MIENG;
            case 5 -> CATEGORY_5_MON_CHAY;
            default -> DEFAULT_CATEGORY;
        };
        return load(path, fallback, width, height);
    }

    public Image loadResource(String resource, double width, double height) {
        return load(null, resource, width, height);
    }

    public void clear() { cache.clear(); }

    private Image load(String path, String fallback, double width, double height) {
        ImageCache.Key key = new ImageCache.Key(path == null ? fallback : path, width, height);
        Image cached = cache.get(key);
        if (cached != null) return cached;
        Image image = storage.load(path, fallback, width, height);
        cache.put(key, image);
        return image;
    }
}
