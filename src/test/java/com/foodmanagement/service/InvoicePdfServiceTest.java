package com.foodmanagement.service;

import com.foodmanagement.dao.InvoicePdfMetadataRepository;
import com.foodmanagement.model.Invoice;
import com.foodmanagement.model.InvoiceDetails;
import com.foodmanagement.model.InvoicePdfMetadata;
import com.foodmanagement.model.OrderDetail;
import com.foodmanagement.model.PaymentMethod;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class InvoicePdfServiceTest {
    private static final long ORDER_ID = 55;
    private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 12, 14, 9, 42, 0);

    @TempDir
    Path temporaryDirectory;

    @Test
    void exportsCashInvoiceWithVietnameseSnapshotsStoredTotalsAndEmbeddedFont() throws Exception {
        InvoiceDetails details = invoice(PaymentMethod.CASH,
                "260000.00", "26000.00", "234000.00", "250000.00", "16000.00",
                List.of(line(1, "Bún bò Huế cay", 2, "65000.00"),
                        line(2, "Trà đá", 2, "65000.00")));
        Path output = temporaryDirectory.resolve("receipt.pdf");

        new InvoicePdfService(metadata("Bàn Sân vườn 2", "Nguyễn Thị Ánh Dương"))
                .write(details, output);

        assertTrue(Files.isRegularFile(output));
        assertTrue(Files.size(output) > 0);
        try (PDDocument document = Loader.loadPDF(output.toFile())) {
            assertEquals(1, document.getNumberOfPages());
            String text = new PDFTextStripper().getText(document);
            assertContainsAll(text, "Food Management", "HÓA ĐƠN THANH TOÁN", "INV-34", "Đơn 55",
                    "14/12/2026 09:42", "Bàn Sân vườn 2", "Nguyễn Thị Ánh Dương",
                    "Bún bò Huế cay", "Trà đá", "130.000 ₫", "260.000 ₫", "26.000 ₫",
                    "234.000 ₫", "250.000 ₫", "16.000 ₫", "Tiền mặt",
                    "Hóa đơn mô phỏng, không có giá trị pháp lý và không thay thế hóa đơn thuế");
            assertTrue(hasEmbeddedFont(document), "At least one TrueType font must be embedded");
        }
        copyPreviewIfRequested(output, "receipt-cash.pdf", "receipt-cash");
    }

    @Test
    void exportsNonzeroSimulatedTransferWithoutDiscount() throws Exception {
        InvoiceDetails details = invoice(PaymentMethod.TRANSFER_SIMULATED,
                "50.00", "0.00", "50.00", "50.00", "0.00",
                List.of(line(1, "Trà sen ướp hoa nhài", 2, "25.00")));
        Path output = temporaryDirectory.resolve("transfer.pdf");

        new InvoicePdfService(metadata("Bàn Lá Trúc", "Đỗ Nhật Ánh")).write(details, output);

        String text = extract(output);
        assertContainsAll(text, "Trà sen ướp hoa nhài", "50 ₫", "Chuyển khoản mô phỏng",
                "Bàn Lá Trúc", "Đỗ Nhật Ánh", "Hóa đơn mô phỏng");
        assertFalse(text.contains("Tiền mặt"));
        assertFalse(text.contains("ngân hàng"));
    }

    @Test
    void exportsZeroTotalExactly() throws Exception {
        InvoiceDetails details = invoice(PaymentMethod.CASH,
                "0.00", "0.00", "0.00", "0.00", "0.00",
                List.of(line(1, "Trà sen ướp hoa nhài", 1, "0.00")));
        Path output = temporaryDirectory.resolve("zero-total.pdf");

        new InvoicePdfService(metadata("Bàn Lá Trúc", "Đỗ Nhật Ánh")).write(details, output);

        assertContainsAll(extract(output), "Trà sen ướp hoa nhài", "0 ₫", "Tiền mặt");
    }

    @Test
    void wrapsLongVietnameseNamesRepeatsTableHeaderAndNumbersEveryPage() throws Exception {
        List<OrderDetail> lines = new ArrayList<>();
        String longName = "Món đặc biệt: phở bò tái chín với rau thơm, hành lá, gừng nướng và nước dùng gia truyền";
        for (int index = 1; index <= 70; index++) {
            lines.add(line(index, "Món số " + index + " - " + longName, 1, "1.00"));
        }
        InvoiceDetails details = invoice(PaymentMethod.CASH,
                "70.00", "7.00", "63.00", "70.00", "7.00", lines);
        Path output = temporaryDirectory.resolve("long-receipt.pdf");

        new InvoicePdfService(metadata("Bàn Bếp mở", "Trần Thị Thu Hà")).write(details, output);

        try (PDDocument document = Loader.loadPDF(output.toFile())) {
            assertTrue(document.getNumberOfPages() >= 2, "Long invoices must continue on later pages");
            String text = new PDFTextStripper().getText(document);
            assertContainsAll(text, "Món số 1", "Món số 70", "Trang 1", "Trang 2", "Thành tiền", "Tiền mặt");
            int itemPages = 0;
            for (int page = 1; page <= document.getNumberOfPages(); page++) {
                PDFTextStripper pageStripper = new PDFTextStripper();
                pageStripper.setStartPage(page);
                pageStripper.setEndPage(page);
                String pageText = pageStripper.getText(document);
                if (pageText.contains("Món số")) {
                    itemPages++;
                    assertTrue(pageText.contains("Thành tiền"),
                            "Every page with invoice rows must repeat the table header");
                }
            }
            assertTrue(itemPages >= 2);
            assertTrue(text.contains("Tổng kết hóa đơn"), "A summary-only final page must be clearly labeled");
            assertTrue(hasEmbeddedFont(document));
        }
        copyPreviewIfRequested(output, "receipt-multipage.pdf", "receipt-multipage");
    }

    @Test
    void formatsMaximumInvoiceValueWithoutFloatingPointConversion() throws Exception {
        BigDecimal maximum = new BigDecimal("999999999999.99");
        InvoiceDetails details = invoice(PaymentMethod.CASH, maximum.toPlainString(), "0.00",
                maximum.toPlainString(), maximum.toPlainString(), "0.00",
                List.of(line(1, "Món giá trị cao", 1000, "999999999.99"),
                        line(2, "Phần bổ sung", 1, "9.99")));
        Path output = temporaryDirectory.resolve("maximum-value.pdf");

        new InvoicePdfService(metadata("Bàn số 1", "Lê An" )).write(details, output);

        assertTrue(extract(output).contains("999.999.999.999,99 ₫"));
    }

    @Test
    void rejectsInconsistentOrUnsupportedInvoiceDataWithoutLeavingPartialFiles() throws Exception {
        InvoiceDetails inconsistent = invoice(PaymentMethod.CASH, "11.00", "0.00", "11.00",
                "11.00", "0.00", List.of(line(1, "Bánh mì", 1, "10.00")));
        InvoicePdfException mismatch = assertThrows(InvoicePdfException.class,
                () -> new InvoicePdfService(metadata("Bàn 1", "Nhân viên 1"))
                        .write(inconsistent, temporaryDirectory.resolve("mismatch.pdf")));
        assertEquals(InvoicePdfException.Reason.INVALID_INVOICE, mismatch.reason());

        InvoiceDetails unsupported = invoice(PaymentMethod.CASH, "1.00", "0.00", "1.00",
                "1.00", "0.00", List.of(line(1, "Ký tự không hỗ trợ: " + new String(Character.toChars(0x10FFFF)),
                        1, "1.00")));
        Path output = temporaryDirectory.resolve("unsupported.pdf");
        InvoicePdfException glyphFailure = assertThrows(InvoicePdfException.class,
                () -> new InvoicePdfService(metadata("Bàn 1", "Nhân viên 1")).write(unsupported, output));
        assertEquals(InvoicePdfException.Reason.UNSUPPORTED_GLYPH, glyphFailure.reason());
        assertFalse(Files.exists(output));
        try (var files = Files.list(temporaryDirectory)) {
            assertTrue(files.noneMatch(path -> path.getFileName().toString().endsWith(".tmp")));
        }
    }

    @Test
    void rejectsExistingOrInvalidDestinationAndDoesNotOverwrite() throws Exception {
        InvoiceDetails details = invoice(PaymentMethod.CASH, "10.00", "0.00", "10.00",
                "10.00", "0.00", List.of(line(1, "Bánh cuốn", 1, "10.00")));
        InvoicePdfService service = new InvoicePdfService(metadata("Bàn 1", "Nhân viên 1"));
        Path existing = temporaryDirectory.resolve("existing.pdf");
        byte[] original = "keep this file".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Files.write(existing, original);

        InvoicePdfException exists = assertThrows(InvoicePdfException.class, () -> service.write(details, existing));
        assertEquals(InvoicePdfException.Reason.DESTINATION_EXISTS, exists.reason());
        assertArrayEquals(original, Files.readAllBytes(existing));

        Path invalid = temporaryDirectory.resolve("missing-folder").resolve("receipt.pdf");
        InvoicePdfException invalidPath = assertThrows(InvoicePdfException.class, () -> service.write(details, invalid));
        assertEquals(InvoicePdfException.Reason.INVALID_DESTINATION, invalidPath.reason());
    }

    @Test
    void concurrentExportsToSameDestinationNeverOverwriteOrLeaveTemporaryFiles() throws Exception {
        InvoiceDetails details = invoice(PaymentMethod.CASH, "10.00", "0.00", "10.00",
                "10.00", "0.00", List.of(line(1, "Bánh cuốn", 1, "10.00")));
        InvoicePdfService service = new InvoicePdfService(metadata("Bàn 1", "Nhân viên 1"));
        Path destination = temporaryDirectory.resolve("concurrent-receipt.pdf");
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<InvoicePdfException.Reason> first = executor.submit(() -> exportAfterStart(
                    service, details, destination, start));
            Future<InvoicePdfException.Reason> second = executor.submit(() -> exportAfterStart(
                    service, details, destination, start));
            start.countDown();

            InvoicePdfException.Reason firstResult = first.get(20, TimeUnit.SECONDS);
            InvoicePdfException.Reason secondResult = second.get(20, TimeUnit.SECONDS);

            assertTrue((firstResult == null && secondResult == InvoicePdfException.Reason.DESTINATION_EXISTS)
                            || (secondResult == null && firstResult == InvoicePdfException.Reason.DESTINATION_EXISTS),
                    () -> "Expected exactly one successful export and one destination conflict, got: "
                            + firstResult + ", " + secondResult);
            assertTrue(Files.isRegularFile(destination));
            assertContainsAll(extract(destination), "HÓA ĐƠN THANH TOÁN", "Bánh cuốn", "10 ₫");
            try (var files = Files.list(temporaryDirectory)) {
                assertTrue(files.noneMatch(path -> path.getFileName().toString().endsWith(".tmp")));
            }
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS), "PDF export workers did not stop");
        }
    }

    private static InvoicePdfException.Reason exportAfterStart(InvoicePdfService service, InvoiceDetails details,
                                                                Path destination, CountDownLatch start)
            throws Exception {
        assertTrue(start.await(10, TimeUnit.SECONDS), "Concurrent PDF export did not start");
        try {
            service.write(details, destination);
            return null;
        } catch (InvoicePdfException failure) {
            return failure.reason();
        }
    }

    @Test
    void rejectsMissingCurrentTableOrCashierMetadata() throws Exception {
        InvoicePdfMetadataRepository missing = (invoiceId, orderId, settledBy) -> Optional.empty();
        InvoiceDetails details = invoice(PaymentMethod.CASH, "10.00", "0.00", "10.00",
                "10.00", "0.00", List.of(line(1, "Bánh cuốn", 1, "10.00")));
        Path output = temporaryDirectory.resolve("no-metadata.pdf");

        InvoicePdfException exception = assertThrows(InvoicePdfException.class,
                () -> new InvoicePdfService(missing).write(details, output));

        assertEquals(InvoicePdfException.Reason.METADATA_NOT_FOUND, exception.reason());
        assertFalse(Files.exists(output));
    }

    @Test
    void sanitizesSuggestedFileNameFromInvoiceNumber() throws Exception {
        InvoiceDetails details = invoiceWithNumber("../INV 34", PaymentMethod.CASH,
                "10.00", "0.00", "10.00", "10.00", "0.00",
                List.of(line(1, "Bánh cuốn", 1, "10.00")));

        String fileName = InvoicePdfService.suggestedFileName(details);

        assertEquals("HoaDon-___INV_34.pdf", fileName);
        assertEquals(fileName, Path.of(fileName).getFileName().toString());
    }

    private static InvoicePdfMetadataRepository metadata(String table, String staff) {
        InvoicePdfMetadata value = new InvoicePdfMetadata(table, staff);
        return (invoiceId, orderId, settledBy) -> Optional.of(value);
    }

    private static InvoiceDetails invoice(PaymentMethod method, String subtotal, String discount, String total,
                                          String received, String change, List<OrderDetail> lines) {
        return invoiceWithNumber("INV-34", method, subtotal, discount, total, received, change, lines);
    }

    private static InvoiceDetails invoiceWithNumber(String number, PaymentMethod method, String subtotal,
                                                    String discount, String total, String received, String change,
                                                    List<OrderDetail> lines) {
        return new InvoiceDetails(new Invoice(34, number, ORDER_ID, 2, new BigDecimal(subtotal),
                new BigDecimal(discount), new BigDecimal(total), new BigDecimal(received), new BigDecimal(change),
                method, PAID_AT), lines);
    }

    private static OrderDetail line(long id, String name, int quantity, String unitPrice) {
        return new OrderDetail(id, ORDER_ID, id, name, quantity, new BigDecimal(unitPrice), null);
    }

    private static String extract(Path pdf) throws Exception {
        try (PDDocument document = Loader.loadPDF(pdf.toFile())) {
            return new PDFTextStripper().getText(document);
        }
    }

    private static boolean hasEmbeddedFont(PDDocument document) throws Exception {
        for (PDPage page : document.getPages()) {
            PDResources resources = page.getResources();
            for (var name : resources.getFontNames()) {
                PDFont font = resources.getFont(name);
                if (font.isEmbedded()) return true;
            }
        }
        return false;
    }

    private static void assertContainsAll(String text, String... expected) {
        for (String value : expected) {
            assertTrue(text.contains(value), () -> "PDF text missing: " + value + "\nExtracted text:\n" + text);
        }
    }

    private void copyPreviewIfRequested(Path source, String fileName, String prefix) throws Exception {
        String configuredDirectory = System.getProperty("foodmanagement.pdfPreviewDir");
        if (configuredDirectory == null || configuredDirectory.isBlank()) return;
        Path directory = Path.of(configuredDirectory).toAbsolutePath().normalize();
        Files.createDirectories(directory);
        Path output = directory.resolve(fileName);
        Files.copy(source, output, StandardCopyOption.REPLACE_EXISTING);
        try (PDDocument document = Loader.loadPDF(output.toFile())) {
            PDFRenderer renderer = new PDFRenderer(document);
            for (int page = 0; page < document.getNumberOfPages(); page++) {
                Path image = directory.resolve(prefix + "-page-" + (page + 1) + ".png");
                ImageIO.write(renderer.renderImageWithDPI(page, 144), "png", image.toFile());
            }
        }
    }
}
