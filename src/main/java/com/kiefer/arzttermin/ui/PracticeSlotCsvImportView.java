package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.service.PortalException;
import com.kiefer.arzttermin.service.PortalWorkflowService;
import com.kiefer.arzttermin.service.SlotCsvParser;
import com.kiefer.arzttermin.service.dto.PortalViews.PracticeDoctorView;
import com.kiefer.arzttermin.service.dto.PortalViews.PracticeLocationView;
import com.kiefer.arzttermin.service.dto.PortalViews.PracticeResourcesView;
import com.kiefer.arzttermin.service.dto.PortalViews.PracticeRoomView;
import com.kiefer.arzttermin.service.dto.SlotCommand;
import com.kiefer.arzttermin.service.dto.SlotCsvImport.InputRow;
import com.kiefer.arzttermin.service.dto.SlotCsvImport.Issue;
import com.kiefer.arzttermin.service.dto.SlotCsvImport.RowResult;
import com.kiefer.arzttermin.service.dto.SlotCsvImport.Status;
import com.kiefer.arzttermin.ui.component.StatusBadge;
import com.kiefer.arzttermin.ui.i18n.I18n;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.upload.Upload;
import com.vaadin.flow.component.upload.UploadI18N;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;
import com.vaadin.flow.server.streams.UploadEvent;
import com.vaadin.flow.server.streams.UploadHandler;
import jakarta.annotation.security.RolesAllowed;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Route(value = PracticeSlotCsvImportView.ROUTE, layout = MainLayout.class)
@RolesAllowed("PRACTICE")
@CssImport("./themes/terminfinder/views/workspaces.css")
public class PracticeSlotCsvImportView extends Composite<Div> implements HasDynamicTitle {

    public static final String ROUTE = "practice/slots/import";

    private final PortalWorkflowService workflow;
    private final SlotCsvParser parser;
    private final ComboBox<PracticeLocationView> location =
            new ComboBox<>(I18n.t("practice.resources.field.location"));
    private final ComboBox<PracticeDoctorView> doctor =
            new ComboBox<>(I18n.t("practice.resources.field.doctor"));
    private final ComboBox<PracticeRoomView> room =
            new ComboBox<>(I18n.t("practice.resources.field.room"));
    private final Div statusMessage = new Div();
    private final Paragraph summary = new Paragraph();
    private final H2 previewTitle = new H2(t("preview_title"));
    private final H2 resultTitle = new H2(t("result"));
    private final Grid<RowResult> results = new Grid<>(RowResult.class, false);
    private final Div resultsCard = new Div();
    private final Button previewButton = new Button(t("preview"), event -> preview());
    private final Button releaseButton = new Button(t("release"), event -> requestRelease());
    private final Upload upload = new Upload(new CsvUploadHandler());
    private final List<PracticeRoomView> activeRooms;

    private byte[] uploadedFile;
    private List<RowResult> currentResults = List.of();

    public PracticeSlotCsvImportView(PortalWorkflowService workflow, SlotCsvParser parser) {
        this.workflow = workflow;
        this.parser = parser;
        PracticeResourcesView resources = workflow.ownPracticeResources();
        activeRooms = resources.rooms().stream().filter(PracticeRoomView::active).toList();
        configureResources(resources);
        configureUpload();
        configureResults();

        Div page = getContent();
        page.addClassNames("content-page", "workspace-page", "csv-import-page");

        Div heading = new Div(backLink(), new H1(t("title")), new Paragraph(t("intro")));
        heading.addClassName("csv-import-heading");

        Div selection = new Div(location, doctor, room);
        selection.addClassName("csv-import-resources");
        Div preparation = new Div(new H2(t("file")), new Paragraph(t("template_help")),
                templateLink(), selection, upload, previewButton, statusMessage);
        preparation.addClassNames("workspace-card", "csv-import-preparation");
        statusMessage.getElement().setAttribute("role", "status");
        statusMessage.getElement().setAttribute("aria-atomic", "true");
        page.add(heading, preparation, resultsCard);
        updateActions();
    }

    @Override
    public String getPageTitle() {
        return t("title") + " | " + BrandLogo.NAME;
    }

    private void configureResources(PracticeResourcesView resources) {
        List<PracticeLocationView> locations = resources.locations().stream().filter(PracticeLocationView::active).toList();
        List<PracticeDoctorView> doctors = resources.doctors().stream().filter(PracticeDoctorView::active).toList();
        location.setItems(locations);
        location.setItemLabelGenerator(value -> value.name() + " · " + value.city());
        doctor.setItems(doctors);
        doctor.setItemLabelGenerator(PracticeDoctorView::displayName);
        room.setItemLabelGenerator(PracticeRoomView::name);
        for (ComboBox<?> field : List.of(location, doctor, room)) {
            field.setWidthFull();
            field.setRequiredIndicatorVisible(true);
        }
        locations.stream().filter(PracticeLocationView::primaryLocation).findFirst()
                .or(() -> locations.stream().findFirst()).ifPresent(location::setValue);
        doctors.stream().findFirst().ifPresent(doctor::setValue);
        updateRooms();
        location.addValueChangeListener(event -> {
            updateRooms();
            clearResults();
        });
        doctor.addValueChangeListener(event -> clearResults());
        room.addValueChangeListener(event -> clearResults());
    }

    private void updateRooms() {
        PracticeLocationView selectedLocation = location.getValue();
        List<PracticeRoomView> rooms = selectedLocation == null ? List.of() : activeRooms.stream()
                .filter(candidate -> candidate.locationId().equals(selectedLocation.id()))
                .toList();
        room.setItems(rooms);
        if (rooms.isEmpty()) {
            room.clear();
        } else {
            room.setValue(rooms.getFirst());
        }
    }

    private Anchor templateLink() {
        Anchor link = new Anchor(DownloadHandler.fromInputStream(event -> {
            byte[] template = SlotCsvParser.template();
            return new DownloadResponse(new ByteArrayInputStream(template), SlotCsvParser.TEMPLATE_FILENAME,
                    "text/csv; charset=UTF-8", template.length);
        }), t("template"));
        link.addClassName("csv-import-link");
        return link;
    }

    private Anchor backLink() {
        Anchor link = new Anchor("practice#practice-slots", t("back"));
        link.addClassName("csv-import-link");
        return link;
    }

    private void configureUpload() {
        upload.setAcceptedFileExtensions(".csv");
        upload.setMaxFiles(1);
        upload.setMaxFileSize(SlotCsvParser.MAX_FILE_BYTES);
        upload.setI18n(new UploadI18N()
                .setAddFiles(new UploadI18N.AddFiles().setOne(t("upload")))
                .setDropFiles(new UploadI18N.DropFiles().setOne(t("drop")))
                .setError(new UploadI18N.Error()
                        .setTooManyFiles(t("one_file"))
                        .setFileIsTooBig(issueText(Issue.FILE_TOO_LARGE))
                        .setIncorrectFileType(t("file_type")))
                .setFile(new UploadI18N.File().setRemove(t("remove_file")).setRetry(t("retry_file"))));
        upload.addFileRemovedListener(event -> forgetFile());
        upload.addFileRejectedListener(event -> statusMessage.setText(event.getErrorMessage()));
        upload.getElement().addEventListener("upload-error", event -> {
            forgetFile();
            statusMessage.setText(t("upload_error"));
        });
    }

    private void configureResults() {
        results.addColumn(row -> row.input().lineNumber()).setHeader(t("line")).setWidth("5rem").setFlexGrow(0);
        addSlotColumn(command -> UiFormat.dateTime(command.startsAt()), "practice.column.time");
        addSlotColumn(command -> UiFormat.specialty(command.specialty()) + " · "
                + UiFormat.appointmentType(command.appointmentType()), "practice.column.appointment");
        addSlotColumn(command -> I18n.t("practice.duration.short", command.durationMinutes()), "practice.column.duration");
        addSlotColumn(command -> UiFormat.billing(command.acceptedBillingTypes()), "practice.column.billing");
        addSlotColumn(command -> I18n.t(command.acceptsNewPatients() ? "common.yes" : "common.no"),
                "practice.field.newPatients");
        addSlotColumn(SlotCommand::treatmentCostInformation, "practice.field.costs");
        results.addColumn(new ComponentRenderer<>(this::statusBadge))
                .setHeader(I18n.t("practice.column.status")).setAutoWidth(true).setFlexGrow(0);
        results.addColumn(row -> row.issue() == null ? "" : issueText(row.issue())).setHeader(t("issue"))
                .setAutoWidth(true).setFlexGrow(1);
        results.setHeight("27rem");
        results.setPageSize(25);
        results.addClassName("workspace-grid");
        results.getElement().setAttribute("aria-label", t("preview_title"));

        previewTitle.getElement().setAttribute("tabindex", "-1");
        resultTitle.getElement().setAttribute("tabindex", "-1");
        summary.getElement().setAttribute("role", "status");
        releaseButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Div actions = new Div(releaseButton, backLink());
        actions.addClassName("csv-import-actions");
        resultsCard.addClassNames("workspace-card", "csv-import-results");
        resultsCard.add(previewTitle, resultTitle, summary, results, actions);
        resultsCard.setVisible(false);
    }

    private void addSlotColumn(Function<SlotCommand, String> formatter, String heading) {
        results.addColumn(row -> row.input().command() == null ? "" : formatter.apply(row.input().command()))
                .setHeader(I18n.t(heading)).setAutoWidth(true);
    }

    private StatusBadge statusBadge(RowResult row) {
        StatusBadge.Tone tone = switch (row.status()) {
            case READY -> StatusBadge.Tone.INFO;
            case DUPLICATE -> StatusBadge.Tone.NEUTRAL;
            case CONFLICT -> StatusBadge.Tone.WARNING;
            case INVALID -> StatusBadge.Tone.DANGER;
            case RELEASED -> StatusBadge.Tone.SUCCESS;
        };
        return StatusBadge.of(t("status." + row.status().name().toLowerCase(Locale.ROOT)), tone);
    }

    private void preview() {
        if (uploadedFile == null || !hasResourceSelection()) {
            return;
        }
        clearResults();
        try {
            List<InputRow> rows = parser.parse(uploadedFile, location.getValue().id(), doctor.getValue().id(),
                    room.getValue().id());
            showResults(workflow.previewSlotCsv(rows), false);
        } catch (SlotCsvParser.FileException exception) {
            statusMessage.setText(issueText(exception.issue()));
        } catch (PortalException exception) {
            statusMessage.setText(I18n.userMessage(exception));
        }
    }

    private void requestRelease() {
        List<InputRow> approved = readyRows();
        if (approved.isEmpty()) {
            return;
        }
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(t("release"));
        dialog.setText(t("confirm", approved.size()));
        dialog.setCancelable(true);
        dialog.setCancelText(I18n.t("practice.common.cancel"));
        dialog.setConfirmText(t("release"));
        dialog.addConfirmListener(event -> release(approved));
        dialog.open();
    }

    private void release(List<InputRow> approved) {
        if (!approved.equals(readyRows())) {
            return;
        }
        releaseButton.setEnabled(false);
        try {
            Map<Integer, RowResult> confirmed = workflow.releaseSlotCsv(approved).stream()
                    .collect(Collectors.toMap(row -> row.input().lineNumber(), Function.identity()));
            List<RowResult> updated = currentResults.stream()
                    .map(row -> confirmed.getOrDefault(row.input().lineNumber(), row))
                    .toList();
            uploadedFile = null;
            upload.clearFileList();
            showResults(updated, true);
        } catch (PortalException exception) {
            statusMessage.setText(I18n.userMessage(exception));
            updateActions();
        }
    }

    private void showResults(List<RowResult> rows, boolean released) {
        currentResults = List.copyOf(rows);
        results.setItems(currentResults);
        previewTitle.setVisible(!released);
        resultTitle.setVisible(released);
        long duplicates = count(Status.DUPLICATE);
        long conflicts = count(Status.CONFLICT);
        long errors = count(Status.INVALID);
        summary.setText(released
                ? t("result_summary", count(Status.RELEASED), duplicates, conflicts, errors)
                : t("preview_summary", count(Status.READY), duplicates, conflicts, errors));
        releaseButton.setVisible(!released);
        resultsCard.setVisible(true);
        statusMessage.setText("");
        updateActions();
        (released ? resultTitle : previewTitle).getElement().executeJs("this.focus()");
    }

    private List<InputRow> readyRows() {
        return currentResults.stream().filter(row -> row.status() == Status.READY).map(RowResult::input).toList();
    }

    private long count(Status status) {
        return currentResults.stream().filter(row -> row.status() == status).count();
    }

    private boolean hasResourceSelection() {
        return location.getValue() != null && doctor.getValue() != null && room.getValue() != null;
    }

    private void clearResults() {
        currentResults = List.of();
        results.setItems(currentResults);
        resultsCard.setVisible(false);
        statusMessage.setText("");
        updateActions();
    }

    private void forgetFile() {
        uploadedFile = null;
        clearResults();
    }

    private void updateActions() {
        previewButton.setEnabled(uploadedFile != null && hasResourceSelection());
        releaseButton.setEnabled(!readyRows().isEmpty());
    }

    private static String issueText(Issue issue) {
        return t("error." + issue.name().toLowerCase(Locale.ROOT));
    }

    private static String t(String key, Object... args) {
        return I18n.t("practice.csv." + key, args);
    }

    private final class CsvUploadHandler implements UploadHandler {
        @Override
        public long getFileSizeMax() {
            return SlotCsvParser.MAX_FILE_BYTES;
        }

        @Override
        public long getRequestSizeMax() {
            return SlotCsvParser.MAX_FILE_BYTES + 16 * 1024;
        }

        @Override
        public long getFileCountMax() {
            return 1;
        }

        @Override
        public void handleUploadRequest(UploadEvent event) throws IOException {
            UI ui = event.getUI();
            ui.accessSynchronously(PracticeSlotCsvImportView.this::forgetFile);
            if (event.getFileSize() > SlotCsvParser.MAX_FILE_BYTES) {
                event.reject();
                return;
            }
            byte[] contents;
            try (InputStream input = event.getInputStream()) {
                contents = input.readNBytes(SlotCsvParser.MAX_FILE_BYTES + 1);
            }
            if (contents.length > SlotCsvParser.MAX_FILE_BYTES) {
                event.reject();
                return;
            }
            ui.accessSynchronously(() -> {
                if (!isAttached()) {
                    return;
                }
                uploadedFile = contents;
                clearResults();
                statusMessage.setText(t("uploaded"));
            });
        }
    }
}
