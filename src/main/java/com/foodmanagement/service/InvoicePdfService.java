package com.foodmanagement.service;

import com.foodmanagement.dao.InvoicePdfMetadataDao;
import com.foodmanagement.dao.InvoicePdfMetadataRepository;
import com.foodmanagement.model.Invoice;
import com.foodmanagement.model.InvoiceDetails;
import com.foodmanagement.model.InvoicePdfMetadata;
import com.foodmanagement.model.OrderDetail;
import com.foodmanagement.model.PaymentMethod;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.SQLException;
import java.text.BreakIterator;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/** Creates a read-only, Vietnamese receipt PDF from an already-authorized invoice snapshot. */
public final class InvoicePdfService {
    private static final PDRectangle PAGE_SIZE = PDRectangle.A5;
    private static final float PAGE_WIDTH = PAGE_SIZE.getWidth();
    private static final float PAGE_HEIGHT = PAGE_SIZE.getHeight();
    private static final float MARGIN = 32f;
    private static final float RIGHT = PAGE_WIDTH - MARGIN;
    private static final float BODY_BOTTOM = 48f;
    private static final float FONT_SIZE = 8.3f;
    private static final float LEADING = 11.5f;
    private static final BigDecimal MAX_INVOICE_AMOUNT = new BigDecimal("999999999999.99");
    private static final BigDecimal MAX_LINE_UNIT_PRICE = new BigDecimal("9999999999.99");
    private static final Locale VIETNAMESE = Locale.forLanguageTag("vi-VN");
    private static final DateTimeFormatter PAID_AT_FORMAT = DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm", VIETNAMESE);
    private static final Color INK = new Color(35, 35, 35);
    private static final Color MUTED = new Color(100, 100, 100);
    private static final Color RULE = new Color(190, 190, 190);

    private final InvoicePdfMetadataRepository metadataRepository;

    public InvoicePdfService() {
        this(new InvoicePdfMetadataDao());
    }

    public InvoicePdfService(InvoicePdfMetadataRepository metadataRepository) {
        this.metadataRepository = Objects.requireNonNull(metadataRepository, "metadataRepository");
    }

    /**
     * Writes to a caller-selected, non-existing destination. Callers should obtain details through
     * PaymentService first; the renderer itself never settles an order or changes invoice data.
     */
    public Path write(InvoiceDetails details, Path destination) throws InvoicePdfException {
        ValidatedInvoice invoice = validate(details);
        Path target = validateDestination(destination);
        InvoicePdfMetadata metadata = loadMetadata(invoice.invoice());
        Path temporary = null;
        boolean targetCreatedByThisCall = false;
        try {
            temporary = Files.createTempFile(target.getParent(), ".foodmanagement-invoice-", ".tmp");
            render(invoice, metadata, temporary);
            if (!Files.isRegularFile(temporary) || Files.size(temporary) == 0) {
                throw new IOException("Generated PDF is empty.");
            }
            copyWithoutReplace(temporary, target);
            targetCreatedByThisCall = true;
            Files.delete(temporary);
            temporary = null;
            return target;
        } catch (FileAlreadyExistsException failure) {
            cleanup(temporary, failure);
            if (targetCreatedByThisCall) cleanupTarget(target, failure);
            throw new InvoicePdfException(InvoicePdfException.Reason.DESTINATION_EXISTS,
                    "Tệp đích đã tồn tại. Hãy chọn tên tệp khác.", failure);
        } catch (InvoicePdfException failure) {
            cleanup(temporary, failure);
            if (targetCreatedByThisCall) cleanupTarget(target, failure);
            throw failure;
        } catch (IOException | RuntimeException failure) {
            cleanup(temporary, failure);
            if (targetCreatedByThisCall) cleanupTarget(target, failure);
            throw new InvoicePdfException(InvoicePdfException.Reason.WRITE_FAILED,
                    "Không thể tạo hóa đơn PDF tại vị trí đã chọn.", failure);
        }
    }

    /**
     * Reads current table and cashier labels for a receipt view. The caller must first obtain the
     * invoice through PaymentService so the active session and role are checked.
     */
    public InvoicePdfMetadata metadataFor(InvoiceDetails details) throws InvoicePdfException {
        ValidatedInvoice invoice = validate(details);
        return loadMetadata(invoice.invoice());
    }

    /** Safe default name for a file chooser; invoice data is never used as a path component unfiltered. */
    public static String suggestedFileName(InvoiceDetails details) throws InvoicePdfException {
        Invoice invoice = validate(details).invoice();
        String safeNumber = invoice.invoiceNumber().replaceAll("[^A-Za-z0-9_-]", "_");
        return "HoaDon-" + safeNumber + ".pdf";
    }

    private static Path validateDestination(Path destination) throws InvoicePdfException {
        if (destination == null || destination.getFileName() == null) {
            throw new InvoicePdfException(InvoicePdfException.Reason.INVALID_DESTINATION,
                    "Đường dẫn tệp PDF không hợp lệ.");
        }
        try {
            Path target = destination.toAbsolutePath().normalize();
            Path parent = target.getParent();
            if (parent == null || !Files.isDirectory(parent) || !Files.isWritable(parent)
                    || Files.isDirectory(target)) {
                throw new InvoicePdfException(InvoicePdfException.Reason.INVALID_DESTINATION,
                        "Thư mục lưu PDF không tồn tại hoặc không có quyền ghi.");
            }
            if (Files.exists(target)) {
                throw new InvoicePdfException(InvoicePdfException.Reason.DESTINATION_EXISTS,
                        "Tệp đích đã tồn tại. Hãy chọn tên tệp khác.");
            }
            return target;
        } catch (InvoicePdfException failure) {
            throw failure;
        } catch (RuntimeException failure) {
            throw new InvoicePdfException(InvoicePdfException.Reason.INVALID_DESTINATION,
                    "Đường dẫn tệp PDF không hợp lệ.", failure);
        }
    }

    private InvoicePdfMetadata loadMetadata(Invoice invoice) throws InvoicePdfException {
        try {
            Optional<InvoicePdfMetadata> result = metadataRepository.findByInvoice(invoice.id(), invoice.orderId(),
                    invoice.settledBy());
            return result.orElseThrow(() -> new InvoicePdfException(
                    InvoicePdfException.Reason.METADATA_NOT_FOUND,
                    "Không tìm thấy thông tin bàn hoặc nhân viên của hóa đơn này."));
        } catch (InvoicePdfException failure) {
            throw failure;
        } catch (SQLException | RuntimeException failure) {
            throw new InvoicePdfException(InvoicePdfException.Reason.METADATA_READ_FAILED,
                    "Không thể đọc thông tin cần thiết để tạo hóa đơn PDF.", failure);
        }
    }

    private static ValidatedInvoice validate(InvoiceDetails details) throws InvoicePdfException {
        try {
            if (details == null) throw new IllegalArgumentException("Invoice details are required.");
            Invoice invoice = details.invoice();
            if (invoice.id() <= 0 || invoice.orderId() <= 0 || invoice.settledBy() <= 0
                    || invoice.invoiceNumber() == null || invoice.invoiceNumber().isBlank()
                    || invoice.invoiceNumber().length() > 30 || hasControl(invoice.invoiceNumber())
                    || invoice.paidAt() == null || invoice.paymentMethod() == null
                    || details.lines().isEmpty()) {
                throw new IllegalArgumentException("Invoice header or lines are incomplete.");
            }
            requireMoney(invoice.subtotal(), MAX_INVOICE_AMOUNT);
            requireMoney(invoice.discountAmount(), MAX_INVOICE_AMOUNT);
            requireMoney(invoice.totalAmount(), MAX_INVOICE_AMOUNT);
            requireMoney(invoice.amountReceived(), MAX_INVOICE_AMOUNT);
            requireMoney(invoice.changeAmount(), MAX_INVOICE_AMOUNT);
            if (invoice.discountAmount().compareTo(invoice.subtotal()) > 0
                    || invoice.subtotal().subtract(invoice.discountAmount()).compareTo(invoice.totalAmount()) != 0
                    || invoice.amountReceived().compareTo(invoice.totalAmount()) < 0
                    || invoice.amountReceived().subtract(invoice.totalAmount()).compareTo(invoice.changeAmount()) != 0) {
                throw new IllegalArgumentException("Stored invoice totals are inconsistent.");
            }
            if (invoice.paymentMethod() == PaymentMethod.TRANSFER_SIMULATED
                    && (invoice.amountReceived().compareTo(invoice.totalAmount()) != 0
                    || invoice.changeAmount().signum() != 0)) {
                throw new IllegalArgumentException("Simulated transfer amounts are inconsistent.");
            }

            BigDecimal linesSubtotal = BigDecimal.ZERO.setScale(2);
            for (OrderDetail line : details.lines()) {
                if (line.id() <= 0 || line.orderId() != invoice.orderId() || line.foodId() <= 0
                        || line.foodNameSnapshot() == null || line.foodNameSnapshot().isBlank()
                        || line.quantity() < 1 || line.quantity() > 1000
                        || hasUnsupportedControl(line.foodNameSnapshot())) {
                    throw new IllegalArgumentException("An invoice line is incomplete.");
                }
                requireMoney(line.unitPrice(), MAX_LINE_UNIT_PRICE);
                BigDecimal lineTotal = line.lineTotal();
                requireMoney(lineTotal, MAX_INVOICE_AMOUNT);
                linesSubtotal = linesSubtotal.add(lineTotal);
                requireMoney(linesSubtotal, MAX_INVOICE_AMOUNT);
            }
            if (linesSubtotal.compareTo(invoice.subtotal()) != 0) {
                throw new IllegalArgumentException("Stored invoice subtotal differs from its line snapshots.");
            }
            return new ValidatedInvoice(invoice, details.lines());
        } catch (RuntimeException failure) {
            throw new InvoicePdfException(InvoicePdfException.Reason.INVALID_INVOICE,
                    "Dữ liệu hóa đơn không đầy đủ hoặc không nhất quán; không thể xuất PDF.", failure);
        }
    }

    private static void requireMoney(BigDecimal value, BigDecimal max) {
        if (value == null || value.signum() < 0 || value.compareTo(max) > 0
                || value.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Invoice amount is outside the stored money range.");
        }
    }

    private static boolean hasControl(String value) {
        return value.codePoints().anyMatch(Character::isISOControl);
    }

    private static boolean hasUnsupportedControl(String value) {
        return value.codePoints().anyMatch(codePoint -> Character.isISOControl(codePoint)
                && !Character.isWhitespace(codePoint));
    }

    private static void render(ValidatedInvoice invoice, InvoicePdfMetadata metadata, Path output)
            throws IOException {
        try (PDDocument document = new PDDocument();
             InputStream regularStream = fontResource("NotoSans-Regular.ttf");
             InputStream boldStream = fontResource("NotoSans-Bold.ttf")) {
            if (regularStream == null || boldStream == null) {
                throw new InvoicePdfException(InvoicePdfException.Reason.FONT_RESOURCE_MISSING,
                        "Không tìm thấy font Noto Sans được đóng gói; không thể bảo đảm dấu tiếng Việt.");
            }
            PDType0Font regular = PDType0Font.load(document, regularStream);
            PDType0Font bold = PDType0Font.load(document, boldStream);
            PDDocumentInformation information = document.getDocumentInformation();
            information.setTitle("Hóa đơn " + invoice.invoice().invoiceNumber());
            information.setAuthor("Food Management");
            information.setSubject("Hóa đơn thanh toán mô phỏng");

            try (Layout layout = new Layout(document, invoice.invoice(), metadata, regular, bold)) {
                for (int index = 0; index < invoice.lines().size(); index++) {
                    OrderDetail line = invoice.lines().get(index);
                    List<String> nameLines = wrap(normalizeWhitespace(line.foodNameSnapshot()), regular,
                            FONT_SIZE, COLUMN_NAME_WIDTH - 8f);
                    float rowHeight = Math.max(LEADING, nameLines.size() * LEADING) + 7f;
                    layout.ensureRoom(rowHeight);
                    layout.drawLine(index + 1, line, nameLines);
                }
                layout.drawTotals(invoice.invoice());
            }
            if (document.getNumberOfPages() > 1) drawPageNumbers(document, regular);
            document.save(output.toFile());
        }
    }

    private static InputStream fontResource(String name) {
        return InvoicePdfService.class.getResourceAsStream("/fonts/" + name);
    }

    private static void drawPageNumbers(PDDocument document, PDType0Font font) throws IOException {
        int count = document.getNumberOfPages();
        for (int index = 0; index < count; index++) {
            String text = "Trang " + (index + 1);
            PDPage page = document.getPage(index);
            try (PDPageContentStream stream = new PDPageContentStream(document, page,
                    PDPageContentStream.AppendMode.APPEND, true, true)) {
                drawCentered(stream, font, text, 7.5f, PAGE_WIDTH / 2f, 22f, MUTED);
            }
        }
    }

    private static List<String> wrap(String text, PDType0Font font, float fontSize, float maxWidth)
            throws IOException {
        if (text.isEmpty()) return List.of("");
        List<String> result = new ArrayList<>();
        String current = "";
        for (String word : text.split(" ")) {
            String candidate = current.isEmpty() ? word : current + " " + word;
            if (width(font, fontSize, candidate) <= maxWidth) {
                current = candidate;
                continue;
            }
            if (!current.isEmpty()) {
                result.add(current);
                current = "";
            }
            List<String> pieces = splitWord(word, font, fontSize, maxWidth);
            for (int index = 0; index < pieces.size() - 1; index++) result.add(pieces.get(index));
            current = pieces.getLast();
        }
        if (!current.isEmpty()) result.add(current);
        return List.copyOf(result);
    }

    private static List<String> splitWord(String word, PDType0Font font, float fontSize, float maxWidth)
            throws IOException {
        if (width(font, fontSize, word) <= maxWidth) return List.of(word);
        BreakIterator iterator = BreakIterator.getCharacterInstance(Locale.ROOT);
        iterator.setText(word);
        List<String> pieces = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int start = iterator.first();
        for (int end = iterator.next(); end != BreakIterator.DONE; start = end, end = iterator.next()) {
            String cluster = word.substring(start, end);
            String candidate = current + cluster;
            if (!current.isEmpty() && width(font, fontSize, candidate) > maxWidth) {
                pieces.add(current.toString());
                current.setLength(0);
            }
            current.append(cluster);
            if (width(font, fontSize, current.toString()) > maxWidth) {
                throw new InvoicePdfException(InvoicePdfException.Reason.UNSUPPORTED_GLYPH,
                        "Một ký tự trong tên món rộng hơn vùng in và không thể dàn trang an toàn.");
            }
        }
        if (!current.isEmpty()) pieces.add(current.toString());
        return List.copyOf(pieces);
    }

    private static float width(PDType0Font font, float size, String text) throws IOException {
        ensureGlyphs(font, text);
        return font.getStringWidth(text) * size / 1000f;
    }

    private static void ensureGlyphs(PDType0Font font, String text) throws IOException {
        try {
            font.encode(text);
        } catch (IllegalArgumentException failure) {
            throw new InvoicePdfException(InvoicePdfException.Reason.UNSUPPORTED_GLYPH,
                    "Font Noto Sans không hỗ trợ một ký tự trong hóa đơn; PDF chưa được ghi.", failure);
        }
    }

    private static String normalizeWhitespace(String value) {
        return value.strip().replaceAll("\\s+", " ");
    }

    private static String money(BigDecimal amount) {
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(VIETNAMESE);
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        DecimalFormat format = new DecimalFormat("#,##0.##", symbols);
        format.setGroupingUsed(true);
        format.setMaximumFractionDigits(2);
        format.setMinimumFractionDigits(0);
        return format.format(amount) + " ₫";
    }

    private static String paymentMethod(PaymentMethod method) {
        return switch (method) {
            case CASH -> "Tiền mặt";
            case TRANSFER_SIMULATED -> "Chuyển khoản mô phỏng";
        };
    }

    private static void cleanup(Path temporary, Exception failure) {
        if (temporary == null) return;
        try {
            Files.deleteIfExists(temporary);
        } catch (IOException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
        }
    }

    private static void cleanupTarget(Path target, Exception failure) {
        try {
            Files.deleteIfExists(target);
        } catch (IOException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
        }
    }

    private static void copyWithoutReplace(Path source, Path target) throws IOException {
        boolean destinationCreated = false;
        try {
            var output = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            destinationCreated = true;
            try (output; InputStream input = Files.newInputStream(source)) {
                input.transferTo(output);
            }
            if (Files.size(source) != Files.size(target)) {
                throw new IOException("PDF output length did not match the completed temporary file.");
            }
        } catch (IOException failure) {
            if (destinationCreated) {
                try {
                    Files.deleteIfExists(target);
                } catch (IOException cleanupFailure) {
                    failure.addSuppressed(cleanupFailure);
                }
            }
            throw failure;
        }
    }

    private static void drawText(PDPageContentStream stream, PDType0Font font, String text,
                                 float size, float x, float y, Color color) throws IOException {
        try {
            font.encode(text);
        } catch (IllegalArgumentException failure) {
            throw new InvoicePdfException(InvoicePdfException.Reason.UNSUPPORTED_GLYPH,
                    "Font Noto Sans không hỗ trợ một ký tự trong hóa đơn; PDF chưa được ghi.", failure);
        }
        stream.beginText();
        stream.setFont(font, size);
        stream.setNonStrokingColor(color);
        stream.newLineAtOffset(x, y);
        stream.showText(text);
        stream.endText();
    }

    private static void drawRight(PDPageContentStream stream, PDType0Font font, String text,
                                  float size, float right, float y, Color color) throws IOException {
        drawText(stream, font, text, size, right - width(font, size, text), y, color);
    }

    private static void drawCentered(PDPageContentStream stream, PDType0Font font, String text,
                                     float size, float center, float y, Color color) throws IOException {
        drawText(stream, font, text, size, center - width(font, size, text) / 2f, y, color);
    }

    private static void drawRule(PDPageContentStream stream, float x1, float x2, float y,
                                 float lineWidth, Color color) throws IOException {
        stream.setStrokingColor(color);
        stream.setLineWidth(lineWidth);
        stream.moveTo(x1, y);
        stream.lineTo(x2, y);
        stream.stroke();
    }

    private static final float COLUMN_STT_WIDTH = 22f;
    private static final float COLUMN_NAME_WIDTH = 145f;
    private static final float COLUMN_QUANTITY_WIDTH = 34f;
    private static final float COLUMN_UNIT_WIDTH = 74f;
    private static final float COLUMN_TOTAL_WIDTH = RIGHT - MARGIN - COLUMN_STT_WIDTH
            - COLUMN_NAME_WIDTH - COLUMN_QUANTITY_WIDTH - COLUMN_UNIT_WIDTH;

    private record ValidatedInvoice(Invoice invoice, List<OrderDetail> lines) { }

    private static final class Layout implements AutoCloseable {
        private final PDDocument document;
        private final Invoice invoice;
        private final InvoicePdfMetadata metadata;
        private final PDType0Font regular;
        private final PDType0Font bold;
        private PDPage page;
        private PDPageContentStream stream;
        private float y;
        private int pageNumber;

        private Layout(PDDocument document, Invoice invoice, InvoicePdfMetadata metadata,
                       PDType0Font regular, PDType0Font bold) throws IOException {
            this.document = document;
            this.invoice = invoice;
            this.metadata = metadata;
            this.regular = regular;
            this.bold = bold;
            startPage(false);
        }

        private void ensureRoom(float rowHeight) throws IOException {
            if (y - rowHeight < BODY_BOTTOM) startPage(true);
        }

        private void drawLine(int number, OrderDetail line, List<String> nameLines) throws IOException {
            float nameX = MARGIN + COLUMN_STT_WIDTH;
            float quantityRight = nameX + COLUMN_NAME_WIDTH + COLUMN_QUANTITY_WIDTH - 5f;
            float unitRight = quantityRight + COLUMN_UNIT_WIDTH;
            drawRightFitted(Integer.toString(number), MARGIN + COLUMN_STT_WIDTH - 5f,
                    COLUMN_STT_WIDTH - 5f, y);
            for (int index = 0; index < nameLines.size(); index++) {
                drawText(stream, regular, nameLines.get(index), FONT_SIZE, nameX + 4f,
                        y - index * LEADING, INK);
            }
            drawRight(stream, regular, Integer.toString(line.quantity()), FONT_SIZE, quantityRight, y, INK);
            drawRightFitted(money(line.unitPrice()), unitRight, COLUMN_UNIT_WIDTH - 6f, y);
            drawRightFitted(money(line.lineTotal()), RIGHT, COLUMN_TOTAL_WIDTH - 4f, y);
            float height = Math.max(LEADING, nameLines.size() * LEADING) + 7f;
            y -= height;
            drawRule(stream, MARGIN, RIGHT, y + 3f, 0.35f, RULE);
        }

        private void drawTotals(Invoice invoice) throws IOException {
            if (y - 160f < BODY_BOTTOM) startSummaryPage();
            y -= 10f;
            drawTotalValue("Tạm tính", money(invoice.subtotal()), false, 9.5f);
            drawTotalValue("Khuyến mại", money(invoice.discountAmount()), false, 9.5f);
            drawTotalValue("Tổng phải thanh toán", money(invoice.totalAmount()), true, 13f);
            drawTotalValue("Phương thức", paymentMethod(invoice.paymentMethod()), false, 9.5f);
            drawTotalValue("Tiền khách đưa", money(invoice.amountReceived()), false, 9.5f);
            drawTotalValue("Tiền thừa", money(invoice.changeAmount()), false, 9.5f);
            y -= 5f;
            drawRule(stream, MARGIN, RIGHT, y, 0.55f, RULE);
            y -= 16f;
            drawText(stream, bold, "Cảm ơn quý khách đã ghé Food Management", 8.8f,
                    MARGIN, y, INK);
            y -= 13f;
            drawWrapped(stream, regular,
                    "Hóa đơn mô phỏng, không có giá trị pháp lý và không thay thế hóa đơn thuế",
                    7.8f, MARGIN, RIGHT - MARGIN, y, MUTED, 10.5f);
        }

        private void drawTotalValue(String label, String value, boolean emphasize, float size)
                throws IOException {
            if (emphasize) {
                y -= 2f;
                drawRule(stream, MARGIN, RIGHT, y + 6f, 0.55f, RULE);
            }
            drawText(stream, emphasize ? bold : regular, label, size, MARGIN, y, INK);
            drawRight(stream, emphasize ? bold : regular, value, size, RIGHT, y, INK);
            y -= emphasize ? 20f : 15f;
        }

        private void drawLabelValue(String label, String value, boolean emphasize, float size)
                throws IOException {
            float currentSize = size;
            PDType0Font valueFont = emphasize ? bold : regular;
            if (emphasize) {
                y -= 2f;
                drawRule(stream, MARGIN, RIGHT, y + 6f, 0.55f, RULE);
            }
            drawText(stream, emphasize ? bold : regular, label, currentSize, MARGIN, y, INK);
            float valueX = MARGIN + 76f;
            List<String> valueLines = wrap(normalizeWhitespace(value), valueFont, currentSize, RIGHT - valueX);
            for (int index = 0; index < valueLines.size(); index++) {
                drawText(stream, valueFont, valueLines.get(index), currentSize,
                        valueX, y - index * LEADING, INK);
            }
            y -= Math.max(emphasize ? 20f : 15f, valueLines.size() * LEADING + 3f);
        }

        private void drawRightFitted(String text, float right, float available, float baseline) throws IOException {
            float size = FONT_SIZE;
            while (size > 5.5f && width(regular, size, text) > available) size -= 0.25f;
            if (width(regular, size, text) > available) {
                throw new InvoicePdfException(InvoicePdfException.Reason.INVALID_INVOICE,
                        "Một giá trị trong hóa đơn rộng hơn cột in.");
            }
            drawRight(stream, regular, text, size, right, baseline, INK);
        }

        private void startPage(boolean continuation) throws IOException {
            openPage();
            if (continuation) drawContinuationHeader();
            else drawFirstHeader();
            drawTableHeader();
        }

        private void startSummaryPage() throws IOException {
            openPage();
            y = PAGE_HEIGHT - 30f;
            drawText(stream, bold, "Food Management", 9f, MARGIN, y, INK);
            drawRight(stream, regular, "Hóa đơn " + invoice.invoiceNumber(), 8.2f, RIGHT, y, MUTED);
            y -= 18f;
            drawText(stream, bold, "Tổng kết hóa đơn", 11f, MARGIN, y, INK);
            y -= 13f;
            drawRule(stream, MARGIN, RIGHT, y, 0.65f, RULE);
            y -= 20f;
        }

        private void openPage() throws IOException {
            if (stream != null) stream.close();
            page = new PDPage(PAGE_SIZE);
            document.addPage(page);
            stream = new PDPageContentStream(document, page);
            pageNumber++;
        }

        private void drawFirstHeader() throws IOException {
            y = PAGE_HEIGHT - 30f;
            drawText(stream, bold, "Food Management", 11f, MARGIN, y, INK);
            y -= 22f;
            drawText(stream, bold, "HÓA ĐƠN THANH TOÁN", 17f, MARGIN, y, INK);
            y -= 21f;
            drawLabelValue("Mã hóa đơn", invoice.invoiceNumber(), false, 8.7f);
            drawLabelValue("Mã đơn hàng", "Đơn " + invoice.orderId(), false, 8.7f);
            drawLabelValue("Thanh toán lúc", PAID_AT_FORMAT.format(invoice.paidAt()), false, 8.7f);
            drawLabelValue("Bàn", metadata.tableName(), false, 8.7f);
            drawLabelValue("Nhân viên", metadata.settledByName(), false, 8.7f);
            y -= 1f;
            drawRule(stream, MARGIN, RIGHT, y, 0.65f, RULE);
            y -= 15f;
        }

        private void drawContinuationHeader() throws IOException {
            y = PAGE_HEIGHT - 30f;
            drawText(stream, bold, "Food Management", 9f, MARGIN, y, INK);
            drawRight(stream, regular, "Hóa đơn " + invoice.invoiceNumber(), 8.2f, RIGHT, y, MUTED);
            y -= 15f;
            drawText(stream, regular, "Danh sách món tiếp theo", 8f, MARGIN, y, MUTED);
            y -= 14f;
            drawRule(stream, MARGIN, RIGHT, y, 0.65f, RULE);
            y -= 15f;
        }

        private void drawTableHeader() throws IOException {
            float nameX = MARGIN + COLUMN_STT_WIDTH;
            float quantityRight = nameX + COLUMN_NAME_WIDTH + COLUMN_QUANTITY_WIDTH - 5f;
            float unitRight = quantityRight + COLUMN_UNIT_WIDTH;
            drawText(stream, bold, "STT", 7.8f, MARGIN, y, MUTED);
            drawText(stream, bold, "Món", 7.8f, nameX + 4f, y, MUTED);
            drawRight(stream, bold, "SL", 7.8f, quantityRight, y, MUTED);
            drawRight(stream, bold, "Đơn giá", 7.8f, unitRight, y, MUTED);
            drawRight(stream, bold, "Thành tiền", 7.8f, RIGHT, y, MUTED);
            y -= 8f;
            drawRule(stream, MARGIN, RIGHT, y, 0.65f, RULE);
            y -= 14f;
        }

        private void drawWrapped(PDPageContentStream target, PDType0Font font, String text, float size,
                                 float x, float maxWidth, float baseline, Color color, float leading)
                throws IOException {
            List<String> lines = wrap(text, font, size, maxWidth);
            for (int index = 0; index < lines.size(); index++) {
                drawText(target, font, lines.get(index), size, x, baseline - index * leading, color);
            }
            y = baseline - Math.max(1, lines.size()) * leading;
        }

        @Override
        public void close() throws IOException {
            if (stream != null) {
                stream.close();
                stream = null;
            }
        }
    }
}
