package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.domain.AppointmentType;
import com.kiefer.arzttermin.domain.BillingType;
import com.kiefer.arzttermin.domain.PvsIntegrationMode;
import com.kiefer.arzttermin.domain.PvsIntegrationStatus;
import com.kiefer.arzttermin.domain.PvsProvider;
import com.kiefer.arzttermin.domain.PvsSyncRunStatus;
import com.kiefer.arzttermin.domain.PvsSyncTrigger;
import com.kiefer.arzttermin.domain.RecurringSlotQuotaStatus;
import com.kiefer.arzttermin.domain.Specialty;
import com.kiefer.arzttermin.domain.SupportedLanguage;
import com.kiefer.arzttermin.service.PortalWorkflowService;
import com.kiefer.arzttermin.service.dto.PortalViews;
import com.kiefer.arzttermin.service.dto.RecurringSlotConflictDecision;
import com.kiefer.arzttermin.service.dto.RecurringSlotConflictItemView;
import com.kiefer.arzttermin.service.dto.RecurringSlotConflictKind;
import com.kiefer.arzttermin.service.dto.RecurringSlotConflictResolution;
import com.kiefer.arzttermin.service.dto.RecurringSlotConflictView;
import com.kiefer.arzttermin.service.dto.RecurringSlotQuotaCommand;
import com.kiefer.arzttermin.service.dto.RecurringSlotQuotaPreview;
import com.kiefer.arzttermin.service.pvs.PvsIntegrationService;
import com.kiefer.arzttermin.service.pvs.dto.PvsIntegrationView;
import com.kiefer.arzttermin.service.pvs.dto.PvsSyncReceipt;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PracticeViewTest {

    private final PortalWorkflowService workflow = mock(PortalWorkflowService.class);
    private final PvsIntegrationService pvsIntegrations = mock(PvsIntegrationService.class);

    @BeforeEach
    void setCurrentUi() {
        UI ui = new UI();
        ui.setLocale(SupportedLanguage.GERMAN.toLocale());
        UI.setCurrent(ui);
    }

    @AfterEach
    void clearCurrentUi() {
        UI.setCurrent(null);
    }

    @Test
    void quotaCardShowsAnEmptyStateUntilAWeeklyQuotaExists() {
        PracticeView view = createView(List.of());
        Div quotaCard = component(view, Div.class, "recurring-quotas-card");

        assertThat(component(quotaCard, Grid.class, "recurring-quotas-grid").isVisible()).isFalse();
        assertThat(component(quotaCard, Div.class, "empty-state").isVisible()).isTrue();
    }

    @Test
    void resourceCardShowsLocationsDoctorsAndRooms() {
        PracticeView view = createView(List.of());
        Div resourceCard = component(view, Div.class, "practice-resources-card");

        assertThat(resourceCard.getElement().getTextRecursively())
                .contains("Praxisstruktur")
                .contains("Praxis am Park")
                .contains("Dr. Miriam Berger")
                .contains("Behandlungsraum 1")
                .contains("Hauptstandort");
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void pvsCardLetsPracticeSelectAProviderAndRequestAdminActivation() {
        when(pvsIntegrations.canRequestActivation()).thenReturn(true);
        PracticeView view = createView(List.of());
        Div pvsCard = component(view, Div.class, "pvs-integration-card");

        assertThat(pvsCard.getElement().getTextRecursively())
                .contains("PVS-Schnittstelle")
                .contains("Nicht beantragt")
                .contains("einmalig frei");
        ComboBox<PvsProvider> provider = (ComboBox) component(
                pvsCard, ComboBox.class, "pvs-provider-select");
        provider.setValue(PvsProvider.MEDATIXX_HEALTHHUB);

        component(pvsCard, Button.class, "pvs-request-activation").click();

        verify(pvsIntegrations).requestActivation(PvsProvider.MEDATIXX_HEALTHHUB);
    }

    @Test
    void activePvsCardShowsLockedProviderModeAndManualSync() {
        Instant now = Instant.parse("2026-11-30T10:00:00Z");
        UUID integrationId = UUID.randomUUID();
        when(pvsIntegrations.ownIntegration()).thenReturn(Optional.of(new PvsIntegrationView(
                integrationId,
                PvsProvider.TOMEDO_PRO,
                PvsIntegrationStatus.ACTIVE,
                PvsIntegrationMode.SIMULATION,
                now.minusSeconds(3600),
                now.minusSeconds(1800),
                now,
                PvsSyncRunStatus.SUCCEEDED,
                "ok",
                false,
                true)));
        when(pvsIntegrations.synchronizeOwn()).thenReturn(
                syncReceipt(integrationId, now, PvsSyncRunStatus.SUCCEEDED));

        PracticeView view = createView(List.of());
        Div pvsCard = component(view, Div.class, "pvs-integration-card");

        assertThat(pvsCard.getElement().getTextRecursively())
                .contains("tomedo.pro")
                .contains("Simulation")
                .contains("Aktiv")
                .contains("Letzter Sync");
        assertThat(components(pvsCard, ComboBox.class, "pvs-provider-select")).isEmpty();

        component(pvsCard, Button.class, "pvs-sync-own").click();

        verify(pvsIntegrations).synchronizeOwn();
    }

    @Test
    void failedPvsSyncIsNotTreatedAsSuccess() {
        Instant now = Instant.parse("2026-11-30T10:00:00Z");
        UUID integrationId = UUID.randomUUID();
        when(pvsIntegrations.synchronizeOwn()).thenReturn(
                syncReceipt(integrationId, now, PvsSyncRunStatus.FAILED));
        PracticeView view = createView(List.of());

        assertThat(view.synchronizeOwnPvs()).isFalse();
    }

    @Test
    void quotaCardShowsExistingRulesAndKeepsTheLargeSlotListVirtualized() {
        PracticeView view = createView(List.of(quota()));
        Div quotaCard = component(view, Div.class, "recurring-quotas-card");
        Grid<?> slots = component(view, Grid.class, "practice-slot-grid");

        assertThat(component(quotaCard, Grid.class, "recurring-quotas-grid").isVisible()).isTrue();
        assertThat(component(quotaCard, Div.class, "empty-state").isVisible()).isFalse();
        assertThat(slots.getStyle().get("height")).isEqualTo("32rem");
        assertThat(slots.isAllRowsVisible()).isFalse();
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void quotaConflictDialogProtectsConfirmedAppointmentsAndSubmitsExplicitReplacementChoice() {
        LocalDate date = LocalDate.now().plusWeeks(1);
        LocalDateTime protectedStart = date.atTime(9, 0);
        LocalDateTime replaceableStart = date.atTime(10, 0);
        UUID protectedId = UUID.randomUUID();
        UUID freeSlotId = UUID.randomUUID();
        RecurringSlotQuotaPreview preview = new RecurringSlotQuotaPreview(2, List.of(
                new RecurringSlotConflictView(
                        protectedStart,
                        20,
                        List.of(new RecurringSlotConflictItemView(
                                protectedId,
                                RecurringSlotConflictKind.CONFIRMED_PRACTICE_APPOINTMENT,
                                protectedStart,
                                30,
                                "PAT-4711",
                                false)),
                        false),
                new RecurringSlotConflictView(
                        replaceableStart,
                        20,
                        List.of(new RecurringSlotConflictItemView(
                                freeSlotId,
                                RecurringSlotConflictKind.FREE_SINGLE_SLOT,
                                replaceableStart,
                                20,
                                "",
                                true)),
                        true)));
        PracticeView view = createView(List.of());
        RecurringSlotQuotaCommand command = new RecurringSlotQuotaCommand(
                UUID.randomUUID(), Specialty.DERMATOLOGY, AppointmentType.CONSULTATION,
                date.getDayOfWeek(), LocalTime.of(9, 0), 20, 2,
                date, date.plusWeeks(1), Set.of(BillingType.STATUTORY), true, "");
        Dialog sourceDialog = new Dialog();
        Button sourceButton = new Button();
        // Overlay construction can clear CurrentInstance when no VaadinService is present.
        UI dialogUi = new UI();
        dialogUi.setLocale(SupportedLanguage.GERMAN.toLocale());
        UI.setCurrent(dialogUi);
        Dialog conflictDialog = view.openConflictResolutionDialog(
                sourceDialog, sourceButton, command, preview);
        assertThat(conflictDialog.getElement().getTextRecursively())
                .contains("haben Vorrang und können nicht gelöscht werden")
                .contains("PAT-4711")
                .contains("Regeltermin wird übersprungen");
        List<RadioButtonGroup> decisions = descendants(conflictDialog)
                .filter(RadioButtonGroup.class::isInstance)
                .map(RadioButtonGroup.class::cast)
                .toList();
        assertThat(decisions).hasSize(1);
        decisions.getFirst().setValue(RecurringSlotConflictResolution.CANCEL_SINGLE_SLOTS);

        RecurringSlotConflictDecision protectedDecision = view.conflictDecision(
                preview.conflicts().getFirst(), null);
        RecurringSlotConflictDecision replacementDecision = view.conflictDecision(
                preview.conflicts().get(1), decisions.getFirst());
        assertThat(protectedDecision.recurringStartsAt()).isEqualTo(protectedStart);
        assertThat(protectedDecision.resolution()).isEqualTo(RecurringSlotConflictResolution.SKIP_RECURRING);
        assertThat(protectedDecision.expectedDeletableSlotIds()).isEmpty();
        assertThat(replacementDecision.recurringStartsAt()).isEqualTo(replaceableStart);
        assertThat(replacementDecision.resolution()).isEqualTo(RecurringSlotConflictResolution.CANCEL_SINGLE_SLOTS);
        assertThat(replacementDecision.expectedDeletableSlotIds()).containsExactly(freeSlotId);
    }

    private PracticeView createView(List<PortalViews.RecurringSlotQuotaView> quotas) {
        UI ui = new UI();
        ui.setLocale(SupportedLanguage.GERMAN.toLocale());
        UI.setCurrent(ui);
        when(workflow.ownPracticeProfile()).thenReturn(new PortalViews.PracticeProfileView(
                UUID.randomUUID(), "Praxis am Park", Set.of(SupportedLanguage.GERMAN)));
        when(workflow.ownPracticeDemand()).thenReturn(new PortalViews.PracticeDemandView(0, 0));
        UUID locationId = UUID.randomUUID();
        when(workflow.ownPracticeResources()).thenReturn(new PortalViews.PracticeResourcesView(
                List.of(new PortalViews.PracticeLocationView(
                        locationId, "Praxis am Park", "Parkstraße 12", "10115", "Berlin", true, true)),
                List.of(new PortalViews.PracticeDoctorView(
                        UUID.randomUUID(), "Dr. Miriam Berger", true)),
                List.of(new PortalViews.PracticeRoomView(
                        UUID.randomUUID(), "Behandlungsraum 1", locationId, "Praxis am Park", true))));
        when(workflow.recurringSlotQuotas()).thenReturn(quotas);
        when(workflow.practiceAppointments()).thenReturn(List.of());
        when(workflow.practiceSlots()).thenReturn(List.of());
        PracticeView view = new PracticeView(workflow, pvsIntegrations);
        // Component construction may clear CurrentInstance without a VaadinService
        // when this test runs as part of the complete suite.
        UI.setCurrent(ui);
        return view;
    }

    private PortalViews.RecurringSlotQuotaView quota() {
        LocalDate from = LocalDate.now().plusDays(1);
        return new PortalViews.RecurringSlotQuotaView(
                UUID.randomUUID(), Specialty.DERMATOLOGY, AppointmentType.CONSULTATION,
                DayOfWeek.MONDAY, LocalTime.of(8, 0), 20, 3,
                from, from.plusMonths(3), Set.of(BillingType.STATUTORY), true,
                "Kassenleistung", RecurringSlotQuotaStatus.ACTIVE, 36, 1, Instant.now());
    }

    private PvsSyncReceipt syncReceipt(
            UUID integrationId,
            Instant completedAt,
            PvsSyncRunStatus status) {
        return new PvsSyncReceipt(
                UUID.randomUUID(), integrationId, PvsProvider.TOMEDO_PRO,
                PvsIntegrationMode.SIMULATION, status,
                PvsSyncTrigger.MANUAL, completedAt.minusSeconds(3600), completedAt,
                3, 2, 1, 0, "ok", completedAt.minusSeconds(2), completedAt);
    }

    private Button button(Component root, String text) {
        return descendants(root)
                .filter(Button.class::isInstance)
                .map(Button.class::cast)
                .filter(candidate -> text.equals(candidate.getText()))
                .findFirst()
                .orElseThrow();
    }

    private <T extends Component> T component(Component root, Class<T> type, String className) {
        return components(root, type, className)
                .findFirst()
                .orElseThrow();
    }

    private <T extends Component> Stream<T> components(Component root, Class<T> type, String className) {
        return descendants(root)
                .filter(type::isInstance)
                .map(type::cast)
                .filter(candidate -> candidate.getClassNames().contains(className))
                ;
    }

    private Stream<Component> descendants(Component component) {
        return Stream.concat(Stream.of(component), component.getChildren().flatMap(this::descendants));
    }
}
