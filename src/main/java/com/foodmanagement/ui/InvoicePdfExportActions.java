package com.foodmanagement.ui;

import javafx.stage.Window;

import java.io.IOException;
import java.nio.file.Path;

/** Operating-system actions used by the receipt dialog and replaceable in JavaFX tests. */
public interface InvoicePdfExportActions {
    Path chooseDestination(Window owner, String suggestedFileName);

    void openWithSystemApplication(Path pdfFile) throws IOException;
}
