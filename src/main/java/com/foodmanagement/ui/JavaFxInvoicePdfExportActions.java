package com.foodmanagement.ui;

import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

/** Native file selection and explicit opening through the OS default PDF application. */
public final class JavaFxInvoicePdfExportActions implements InvoicePdfExportActions {
    @Override
    public Path chooseDestination(Window owner, String suggestedFileName) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Lưu hóa đơn PDF");
        chooser.setInitialFileName(suggestedFileName);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Tệp PDF (*.pdf)", "*.pdf"));
        File selected = chooser.showSaveDialog(owner);
        return selected == null ? null : selected.toPath();
    }

    @Override
    public void openWithSystemApplication(Path pdfFile) throws IOException {
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            throw new IOException("Máy này không hỗ trợ mở tệp bằng ứng dụng mặc định.");
        }
        Desktop.getDesktop().open(pdfFile.toFile());
    }
}
