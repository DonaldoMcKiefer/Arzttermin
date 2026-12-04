package com.kiefer.arzttermin.service;

import com.kiefer.arzttermin.domain.AppointmentType;
import com.kiefer.arzttermin.domain.BillingType;
import com.kiefer.arzttermin.domain.Specialty;
import com.kiefer.arzttermin.service.dto.SlotCsvImport.InputRow;
import com.kiefer.arzttermin.service.dto.SlotCsvImport.Issue;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class SlotCsvParserTest {

    private static final String REQUIRED_HEADER =
            "Start;Dauer_Minuten;Fachrichtung;Terminart;Abrechnungsarten;Neupatienten";
    private static final String VALID_ROW =
            "2030-06-07 10:30;20;Hautarzt / Dermatologie;Hautkrebs-Screening;Kassentermin|Privat;Ja";
    private final SlotCsvParser parser = new SlotCsvParser();

    @Test
    void excelTemplateRoundTripsTheHeaderAndAcceptsQuotedCostInformation() {
        String header = new String(SlotCsvParser.template(), StandardCharsets.UTF_8);
        assertThat(header).isEqualTo("\uFEFF" + REQUIRED_HEADER + ";Behandlungskosten\r\n");
        UUID locationId = UUID.randomUUID();
        UUID doctorId = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();

        List<InputRow> rows = parser.parse(bytes(header + VALID_ROW + ";\"Hinweis: 25 €; ggf. \"\"Rückfrage\"\"\"\r\n"),
                locationId, doctorId, roomId);

        assertThat(rows).singleElement().satisfies(row -> {
            assertThat(row.lineNumber()).isEqualTo(2);
            assertThat(row.issue()).isNull();
            var command = row.command();
            assertThat(command.startsAt()).isEqualTo(LocalDateTime.of(2030, 6, 7, 10, 30));
            assertThat(command.durationMinutes()).isEqualTo(20);
            assertThat(command.specialty()).isEqualTo(Specialty.DERMATOLOGY);
            assertThat(command.appointmentType()).isEqualTo(AppointmentType.SKIN_CANCER_SCREENING);
            assertThat(command.acceptedBillingTypes()).containsExactlyInAnyOrder(BillingType.STATUTORY, BillingType.PRIVATE);
            assertThat(command.acceptsNewPatients()).isTrue();
            assertThat(command.treatmentCostInformation()).isEqualTo("Hinweis: 25 €; ggf. \"Rückfrage\"");
            assertThat(command.locationId()).isEqualTo(locationId);
            assertThat(command.doctorId()).isEqualTo(doctorId);
            assertThat(command.roomId()).isEqualTo(roomId);
        });
    }

    @Test
    void acceptsCommaCsvAndGermanExcelDatesWithoutTheCostColumn() {
        String source = "\r\n" + REQUIRED_HEADER.replace(';', ',') + "\r\n"
                + "\"7.6.2030 9:05:00\",30,GYNÄKOLOGIE,CONSULTATION,PRIVATE,Nein";

        assertThat(parse(source)).singleElement().satisfies(row -> {
            assertThat(row.lineNumber()).isEqualTo(3);
            assertThat(row.issue()).isNull();
            assertThat(row.command().specialty()).isEqualTo(Specialty.GYNECOLOGY);
            assertThat(row.command().startsAt()).isEqualTo(LocalDateTime.of(2030, 6, 7, 9, 5));
            assertThat(row.command().acceptsNewPatients()).isFalse();
            assertThat(row.command().treatmentCostInformation()).isEmpty();
        });
    }

    @Test
    void keepsPhysicalLineNumbersAfterQuotedMultilineFieldsAndReportsInvalidRows() {
        var rows = parse(REQUIRED_HEADER + ";Behandlungskosten\r\n"
                + VALID_ROW + ";\"erste Zeile\r\nzweite Zeile\"\r\n\r\n"
                + VALID_ROW.replace("2030-06-07", "2030-02-31") + ";\r\n"
                + VALID_ROW.replace(";20;", ";2;") + ";\r\n"
                + VALID_ROW.replace("Kassentermin|Privat", "Kassentermin|") + ";\r\n"
                + VALID_ROW.replace(";Ja", ";vielleicht") + ";\r\n"
                + VALID_ROW + ";" + "x".repeat(301) + "\r\n"
                + VALID_ROW);

        assertThat(rows).extracting(InputRow::lineNumber).containsExactly(2, 5, 6, 7, 8, 9, 10);
        assertThat(rows.getFirst().command().treatmentCostInformation()).isEqualTo("erste Zeile\nzweite Zeile");
        assertThat(rows.subList(1, rows.size())).extracting(InputRow::issue).containsExactly(
                Issue.INVALID_START, Issue.INVALID_DURATION, Issue.INVALID_BILLING, Issue.INVALID_NEW_PATIENTS,
                Issue.INVALID_COST, Issue.INVALID_COLUMN_COUNT);
        assertThat(rows.subList(1, rows.size())).allMatch(row -> row.command() == null);
    }

    @Test
    void rejectsUnsupportedFilesAndEnforcesBothImportLimits() {
        assertFileIssue(SlotCsvParser.template(), Issue.EMPTY_FILE);
        assertFileIssue(bytes(REQUIRED_HEADER + ";Patient\n" + VALID_ROW + ";Name"), Issue.INVALID_HEADER);
        assertFileIssue(bytes(REQUIRED_HEADER + ";\0\n"), Issue.MALFORMED_CSV);
        assertFileIssue(bytes(REQUIRED_HEADER + "\n\"" + VALID_ROW), Issue.MALFORMED_CSV);
        assertFileIssue(new byte[]{(byte) 0xC3, 0x28}, Issue.INVALID_ENCODING);
        assertFileIssue(new byte[SlotCsvParser.MAX_FILE_BYTES + 1], Issue.FILE_TOO_LARGE);
        assertFileIssue(bytes(REQUIRED_HEADER + "\n" + (VALID_ROW + "\n").repeat(SlotCsvParser.MAX_ROWS + 1)),
                Issue.TOO_MANY_ROWS);
        assertThat(parse(REQUIRED_HEADER + "\n" + (VALID_ROW + "\n").repeat(SlotCsvParser.MAX_ROWS)))
                .hasSize(SlotCsvParser.MAX_ROWS);
    }

    private List<InputRow> parse(String source) {
        return parser.parse(bytes(source), null, null, null);
    }

    private void assertFileIssue(byte[] source, Issue issue) {
        assertThatExceptionOfType(SlotCsvParser.FileException.class)
                .isThrownBy(() -> parser.parse(source, null, null, null))
                .satisfies(exception -> assertThat(exception.issue()).isEqualTo(issue));
    }

    private static byte[] bytes(String source) {
        return source.getBytes(StandardCharsets.UTF_8);
    }
}
