package com.foodmanagement.ui;

import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

/** A small, consistent outline icon set drawn with JavaFX vector paths. */
public final class IconFactory {
    public enum Name {
        BRAND("M15 3.5a8.5 8.5 0 1 0 0 17a8.5 8.5 0 0 0 0-17Z "
                + "M15 6.5a5.5 5.5 0 1 0 0 11a5.5 5.5 0 0 0 0-11Z "
                + "M3 4v5a2 2 0 0 0 4 0V4M5 4v16 "
                + "M11.5 12h2l1.5 1.5l3-3"),
        OVERVIEW("M3 10.5L12 3l9 7.5M5.5 9.5V20h13V9.5M9 20v-6h6v6"),
        ACCOUNTS("M16 20v-1.5a3.5 3.5 0 0 0-3.5-3.5h-5A3.5 3.5 0 0 0 4 18.5V20 "
                + "M10 11a3.5 3.5 0 1 0 0-7a3.5 3.5 0 0 0 0 7 "
                + "M17 4.5a3.5 3.5 0 0 1 0 6.8M17 15h.5a3.5 3.5 0 0 1 3.5 3.5V20"),
        SEARCH("M10.8 18a7.2 7.2 0 1 0 0-14.4a7.2 7.2 0 0 0 0 14.4Z M16 16l4.5 4.5"),
        ADD("M12 5v14M5 12h14"),
        BACK("M19 12H5M11 6l-6 6l6 6"),
        EDIT("M14 5l5 5M4 20l4.5-1l10.8-10.8a2.1 2.1 0 0 0-3-3L5.5 16L4 20Z"),
        REFRESH("M20 7v5h-5M4 17v-5h5M5.5 9a7 7 0 0 1 11.8-2L20 12M4 12l2.7 5a7 7 0 0 0 11.8-2"),
        EYE("M2.5 12s3.2-6 9.5-6s9.5 6 9.5 6s-3.2 6-9.5 6s-9.5-6-9.5-6Z M12 9a3 3 0 1 0 0 6a3 3 0 0 0 0-6Z"),
        EYE_OFF("M3 3l18 18M10.6 6.2A10.8 10.8 0 0 1 12 6c6.3 0 9.5 6 9.5 6a15 15 0 0 1-3.1 3.8M6.2 6.5C3.8 8.1 2.5 12 2.5 12s3.2 6 9.5 6c1.2 0 2.3-.2 3.3-.6M10 10a3 3 0 0 0 4 4"),
        KEY("M14.5 9a4.5 4.5 0 1 0-1.3 3.2L20 19v-3h-3v-3h-2.1l-1.7-1.7"),
        LOGOUT("M10 4H5a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h5M14 16l4-4l-4-4M8 12h10"),
        MORE("M5 12h.01M12 12h.01M19 12h.01"),
        USER("M20 20v-1.2a4.8 4.8 0 0 0-4.8-4.8H8.8A4.8 4.8 0 0 0 4 18.8V20M12 11a4 4 0 1 0 0-8a4 4 0 0 0 0 8Z"),
        SIGN_IN("M13 5h5a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2h-5M10 16l4-4l-4-4M14 12H3"),
        ACTIVATE("M12 3v6M9 6h6M5 11.5a7 7 0 1 0 2.4-5.3"),
        DISABLE("M5 5l14 14M8.5 4.2A8.5 8.5 0 1 1 4 12"),
        CHECK("M4 12.5l5 5L20 6"),
        WARNING("M12 3L2.8 20h18.4L12 3ZM12 9v5M12 17.3v.1"),
        ERROR("M5 5l14 14M19 5L5 19"),
        DELETE("M4 7h16M10 11v6M14 11v6M6 7l1 14h10l1-14M9 7V4h6v3"),
        CATEGORY("M4 5h7v6H4zM13 5h7v6h-7zM4 13h7v6H4zM13 13h7v6h-7z"),
        FOOD("M4 8h16l-1.5 12h-13L4 8ZM3 8l2-4h14l2 4M9 12v4M15 12v4"),
        PROMOTION("M20 13L12.5 20.5a2.1 2.1 0 0 1-3 0L3.5 14.5a2.1 2.1 0 0 1 0-3L11 4h8v8ZM15.5 8.5h.01"),
        TABLES("M3 7h18M5 7v13M19 7v13M3 12h18M3 17h18"),
        RECEIPT("M6 3l3 2 3-2 3 2 3-2v18l-3-2-3 2-3-2-3 2V3ZM9 9h6M9 13h6M9 16h3"),
        STATISTICS("M4 20h16M7 17v-5M12 17V8M17 17V4"),
        SALES("M4 5h2l2.2 11h9.7l2-8H7M9 20a1 1 0 1 0 0-.01M17 20a1 1 0 1 0 0-.01"),
        ASSISTANT("M4 5.5A2.5 2.5 0 0 1 6.5 3h11A2.5 2.5 0 0 1 20 5.5v9a2.5 2.5 0 0 1-2.5 2.5H11l-5 4v-4.2A2.5 2.5 0 0 1 4 14.5v-9ZM8 8h8M8 12h5");

        private final String path;
        Name(String path) { this.path = path; }
    }

    private IconFactory() { }

    public static SVGPath create(Name name) {
        SVGPath icon = new SVGPath();
        icon.setContent(name.path);
        icon.getStyleClass().add("line-icon");
        icon.setStrokeLineCap(StrokeLineCap.ROUND);
        icon.setStrokeLineJoin(StrokeLineJoin.ROUND);
        icon.setStrokeWidth(1.7);
        icon.setFill(javafx.scene.paint.Color.TRANSPARENT);
        icon.setScaleX(0.78);
        icon.setScaleY(0.78);
        icon.setMouseTransparent(true);
        return icon;
    }
}
