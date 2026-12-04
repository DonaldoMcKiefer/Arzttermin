package com.kiefer.arzttermin.service;

import com.kiefer.arzttermin.domain.AppointmentType;
import com.kiefer.arzttermin.domain.BillingType;
import com.kiefer.arzttermin.domain.Specialty;
import com.kiefer.arzttermin.service.dto.SlotCommand;
import com.kiefer.arzttermin.service.dto.SlotCsvImport;
import com.kiefer.arzttermin.service.dto.SlotCsvImport.InputRow;
import com.kiefer.arzttermin.service.dto.SlotCsvImport.Issue;
import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

@Component
public class SlotCsvParser {

    public static final int MAX_FILE_BYTES = 256 * 1024;
    public static final int MAX_ROWS = SlotCsvImport.MAX_ROWS;
    public static final String TEMPLATE_FILENAME = "freie-termine-vorlage.csv";

    private static final String BOM = "\uFEFF";
    private static final List<String> HEADERS = List.of(
            "Start", "Dauer_Minuten", "Fachrichtung", "Terminart",
            "Abrechnungsarten", "Neupatienten", "Behandlungskosten");
    private static final int REQUIRED_COLUMNS = HEADERS.size() - 1;
    private static final List<DateTimeFormatter> START_FORMATS = List.of(
            startFormat("uuuu-MM-dd H:mm[:ss]"),
            startFormat("uuuu-MM-dd'T'H:mm[:ss]"),
            startFormat("d.M.uuuu H:mm[:ss]"));

    public static byte[] template() {
        return (BOM + String.join(";", HEADERS) + "\r\n").getBytes(StandardCharsets.UTF_8);
    }

    public List<InputRow> parse(byte[] file, UUID locationId, UUID doctorId, UUID roomId) {
        String source = decode(file);
        String headerLine = source.lines().filter(line -> !line.isBlank()).findFirst()
                .orElseThrow(() -> new FileException(Issue.EMPTY_FILE));
        char delimiter = headerLine.indexOf(';') >= 0 ? ';' : ',';
        List<CsvRow> records = readRows(source, delimiter);
        List<String> headers = records.getFirst().fields();
        if (!matchesHeader(headers)) {
            throw new FileException(Issue.INVALID_HEADER);
        }
        if (records.size() == 1) {
            throw new FileException(Issue.EMPTY_FILE);
        }
        return records.subList(1, records.size()).stream()
                .map(row -> parseRow(row, headers.size(), locationId, doctorId, roomId))
                .toList();
    }

    private static String decode(byte[] file) {
        if (file == null || file.length == 0) {
            throw new FileException(Issue.EMPTY_FILE);
        }
        if (file.length > MAX_FILE_BYTES) {
            throw new FileException(Issue.FILE_TOO_LARGE);
        }
        try {
            String decoded = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(file)).toString();
            if (decoded.indexOf('\0') >= 0) {
                throw new FileException(Issue.MALFORMED_CSV);
            }
            return decoded.startsWith(BOM) ? decoded.substring(1) : decoded;
        } catch (CharacterCodingException exception) {
            throw new FileException(Issue.INVALID_ENCODING);
        }
    }

    private static boolean matchesHeader(List<String> fields) {
        if (fields.size() != REQUIRED_COLUMNS && fields.size() != HEADERS.size()) {
            return false;
        }
        for (int index = 0; index < fields.size(); index++) {
            if (!HEADERS.get(index).equalsIgnoreCase(fields.get(index).strip())) {
                return false;
            }
        }
        return true;
    }

    private static InputRow parseRow(
            CsvRow row, int columnCount, UUID locationId, UUID doctorId, UUID roomId) {
        List<String> fields = row.fields();
        if (fields.size() != columnCount) {
            return new InputRow(row.lineNumber(), null, Issue.INVALID_COLUMN_COUNT);
        }
        try {
            LocalDateTime start = parseStart(fields.get(0));
            int duration = parseDuration(fields.get(1));
            Specialty specialty = parseOption(
                    fields.get(2), Specialty.values(), Specialty::getLabel, Issue.INVALID_SPECIALTY);
            AppointmentType type = parseOption(
                    fields.get(3), AppointmentType.values(), AppointmentType::getLabel, Issue.INVALID_APPOINTMENT_TYPE);
            Set<BillingType> billing = parseBilling(fields.get(4));
            boolean newPatients = parseNewPatients(fields.get(5));
            String cost = fields.size() == HEADERS.size() ? fields.get(6).strip() : "";
            if (cost.length() > 300 || cost.chars().anyMatch(c -> Character.isISOControl(c) && c != '\n' && c != '\t')) {
                throw new RowException(Issue.INVALID_COST);
            }
            return new InputRow(row.lineNumber(), new SlotCommand(
                    specialty, type, start, duration, billing, newPatients, cost,
                    locationId, doctorId, roomId), null);
        } catch (RowException exception) {
            return new InputRow(row.lineNumber(), null, exception.issue);
        }
    }

    private static LocalDateTime parseStart(String value) {
        String candidate = value.strip();
        for (DateTimeFormatter format : START_FORMATS) {
            try {
                LocalDateTime parsed = LocalDateTime.parse(candidate, format);
                if (parsed.getYear() > 0 && parsed.getYear() <= 9999) {
                    return parsed;
                }
            } catch (DateTimeParseException ignored) {
                // Try the next supported calendar format.
            }
        }
        throw new RowException(Issue.INVALID_START);
    }

    private static DateTimeFormatter startFormat(String pattern) {
        return DateTimeFormatter.ofPattern(pattern, Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);
    }

    private static int parseDuration(String value) {
        try {
            int duration = Integer.parseInt(value.strip());
            if (duration >= 5 && duration <= 240) {
                return duration;
            }
        } catch (NumberFormatException ignored) {
            // Report the duration error consistently for bad values and out-of-range values.
        }
        throw new RowException(Issue.INVALID_DURATION);
    }

    private static <E extends Enum<E>> E parseOption(String value, E[] options, Function<E, String> label, Issue issue) {
        String candidate = value.strip();
        for (E option : options) {
            if (option.name().equalsIgnoreCase(candidate)) {
                return option;
            }
            String displayLabel = label.apply(option);
            if (displayLabel.equalsIgnoreCase(candidate)) {
                return option;
            }
            for (String alias : displayLabel.split(" / ")) {
                if (alias.equalsIgnoreCase(candidate)) {
                    return option;
                }
            }
        }
        throw new RowException(issue);
    }

    private static Set<BillingType> parseBilling(String cell) {
        EnumSet<BillingType> types = EnumSet.noneOf(BillingType.class);
        for (String option : cell.split("\\|", -1)) {
            types.add(switch (option.strip().toLowerCase(Locale.ROOT)) {
                case "kasse", "gesetzlich" -> BillingType.STATUTORY;
                case "privat" -> BillingType.PRIVATE;
                case "selbstzahler" -> BillingType.SELF_PAY;
                default -> parseOption(option, BillingType.values(), BillingType::getLabel, Issue.INVALID_BILLING);
            });
        }
        return types;
    }

    private static boolean parseNewPatients(String value) {
        return switch (value.strip().toLowerCase(Locale.ROOT)) {
            case "ja", "true", "1", "yes", "wahr" -> true;
            case "nein", "false", "0", "no", "falsch" -> false;
            default -> throw new RowException(Issue.INVALID_NEW_PATIENTS);
        };
    }

    private static List<CsvRow> readRows(String source, char delimiter) {
        List<CsvRow> rows = new ArrayList<>();
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        int line = 1;
        int recordStart = 1;
        boolean quoted = false;
        boolean closedQuote = false;

        for (int index = 0; index < source.length(); index++) {
            char current = source.charAt(index);
            boolean lineBreak = current == '\r' || current == '\n';
            if (lineBreak) {
                if (current == '\r' && index + 1 < source.length() && source.charAt(index + 1) == '\n') {
                    index++;
                }
                line++;
            }

            if (quoted) {
                if (current == '"' && index + 1 < source.length() && source.charAt(index + 1) == '"') {
                    field.append('"');
                    index++;
                } else if (current == '"') {
                    quoted = false;
                    closedQuote = true;
                } else {
                    field.append(lineBreak ? '\n' : current);
                }
            } else if (current == delimiter || lineBreak) {
                fields.add(field.toString());
                field.setLength(0);
                closedQuote = false;
                if (lineBreak) {
                    appendRow(rows, recordStart, fields);
                    fields.clear();
                    recordStart = line;
                }
            } else if (closedQuote) {
                throw new FileException(Issue.MALFORMED_CSV);
            } else if (current == '"') {
                if (!field.isEmpty()) {
                    throw new FileException(Issue.MALFORMED_CSV);
                }
                quoted = true;
            } else {
                field.append(current);
            }
        }

        if (quoted) {
            throw new FileException(Issue.MALFORMED_CSV);
        }
        fields.add(field.toString());
        appendRow(rows, recordStart, fields);
        if (rows.isEmpty()) {
            throw new FileException(Issue.EMPTY_FILE);
        }
        return rows;
    }

    private static void appendRow(List<CsvRow> rows, int line, List<String> fields) {
        if (fields.size() == 1 && fields.getFirst().isBlank()) {
            return;
        }
        if (rows.size() == MAX_ROWS + 1) {
            throw new FileException(Issue.TOO_MANY_ROWS);
        }
        rows.add(new CsvRow(line, List.copyOf(fields)));
    }

    private record CsvRow(int lineNumber, List<String> fields) {
    }

    public static final class FileException extends IllegalArgumentException {
        private final Issue issue;

        private FileException(Issue issue) {
            super(issue.name());
            this.issue = issue;
        }

        public Issue issue() {
            return issue;
        }
    }

    private static final class RowException extends IllegalArgumentException {
        private final Issue issue;

        private RowException(Issue issue) {
            this.issue = issue;
        }
    }
}
