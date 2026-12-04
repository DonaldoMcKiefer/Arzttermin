package com.kiefer.arzttermin.service.dto;

/** Data exchanged between the CSV parser, scheduling workflow and import preview. */
public final class SlotCsvImport {

    public static final int MAX_ROWS = 200;

    private SlotCsvImport() {
    }

    public enum Issue {
        EMPTY_FILE,
        FILE_TOO_LARGE,
        INVALID_ENCODING,
        INVALID_HEADER,
        MALFORMED_CSV,
        TOO_MANY_ROWS,
        INVALID_COLUMN_COUNT,
        INVALID_START,
        INVALID_DURATION,
        INVALID_SPECIALTY,
        INVALID_APPOINTMENT_TYPE,
        INVALID_BILLING,
        INVALID_NEW_PATIENTS,
        INVALID_COST,
        PAST_START,
        INVALID_LOCAL_TIME,
        INVALID_RESOURCES
    }

    public enum Status {
        READY,
        DUPLICATE,
        CONFLICT,
        INVALID,
        RELEASED
    }

    public record InputRow(int lineNumber, SlotCommand command, Issue issue) {
    }

    public record RowResult(InputRow input, Status status, Issue issue) {
    }
}
