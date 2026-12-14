package com.foodmanagement.service;

import java.io.IOException;

/** Safe, actionable failure categories for simulated invoice PDF export. */
public final class InvoicePdfException extends IOException {
    public enum Reason {
        INVALID_INVOICE,
        METADATA_NOT_FOUND,
        METADATA_READ_FAILED,
        FONT_RESOURCE_MISSING,
        UNSUPPORTED_GLYPH,
        INVALID_DESTINATION,
        DESTINATION_EXISTS,
        WRITE_FAILED
    }

    private final Reason reason;

    public InvoicePdfException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public InvoicePdfException(Reason reason, String message, Throwable cause) {
        super(message, cause);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
