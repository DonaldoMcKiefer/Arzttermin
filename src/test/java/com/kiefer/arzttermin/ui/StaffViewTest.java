package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.domain.SupportedLanguage;
import com.kiefer.arzttermin.domain.PvsIntegrationMode;
import com.kiefer.arzttermin.domain.PvsIntegrationStatus;
import com.kiefer.arzttermin.domain.PvsProvider;
import com.kiefer.arzttermin.domain.PvsSyncRunStatus;
import com.kiefer.arzttermin.domain.PvsSyncTrigger;
import com.kiefer.arzttermin.service.PortalWorkflowService;
import com.kiefer.arzttermin.service.SessionAuditService;
import com.kiefer.arzttermin.service.dto.SessionAuditView;
import com.kiefer.arzttermin.service.pvs.PvsIntegrationService;
import com.kiefer.arzttermin.service.pvs.dto.PvsIntegrationAdminView;
import com.kiefer.arzttermin.service.pvs.dto.PvsSyncReceipt;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.component.textfield.TextField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StaffViewTest {

    private final PortalWorkflowService workflow = mock(PortalWorkflowService.class);
    private final SessionAuditService sessionAudits = mock(SessionAuditService.class);
    private final PvsIntegrationService pvsIntegrations = mock(PvsIntegrationService.class);

    @AfterEach
    void clearCurrentUi() {
        UI.setCurrent(null);
    }

    @Test
    void sessionLogIsLazyAndHiddenBehindItsOwnTab() {
        StaffView view = createView();

        Tabs tabs = component(view, Tabs.class, "staff-workspace-tabs");
        List<Div> tabContents = components(view, Div.class, "staff-tab-content").toList();

        assertThat(tabs.getSelectedIndex()).isZero();
        assertThat(tabContents).hasSize(3);
        assertThat(tabContents.get(0).isVisible()).isTrue();
        assertThat(tabContents.get(1).isVisible()).isFalse();
        assertThat(tabContents.get(2).isVisible()).isFalse();
        verify(sessionAudits, never()).findSessions(any(Pageable.class));
        verify(pvsIntegrations, never()).findIntegrations(any(Pageable.class));
    }

    @Test
    void selectingSessionTabLoadsTwentyRowsPerPageAndCanAdvance() {
        PageRequest firstPage = PageRequest.of(0, 20);
        PageRequest secondPage = PageRequest.of(1, 20);
        when(sessionAudits.findSessions(any(Pageable.class))).thenAnswer(invocation -> {
            Pageable pageable = invocation.getArgument(0);
            if (pageable.getPageNumber() == 0) {
                return new PageImpl<>(List.of(activeSession()), pageable, 25);
            }
            return new PageImpl<>(
                    IntStream.range(0, 5).mapToObj(ignored -> endedSession()).toList(),
                    pageable,
                    25);
        });
        StaffView view = createView();

        component(view, Tabs.class, "staff-workspace-tabs").setSelectedIndex(1);

        Grid<?> grid = component(view, Grid.class, "session-audit-grid");
        Div pagination = component(view, Div.class, "session-pagination");
        Span pageLabel = component(view, Span.class, "session-page-label");
        Button next = component(view, Button.class, "session-page-next");
        assertThat(grid.isVisible()).isTrue();
        assertThat(pagination.isVisible()).isTrue();
        assertThat(pageLabel.getText()).isEqualTo("Seite 1 von 2 · 25 Sessions");
        assertThat(next.isEnabled()).isTrue();
        verify(sessionAudits).findSessions(firstPage);

        next.click();

        assertThat(pageLabel.getText()).isEqualTo("Seite 2 von 2 · 25 Sessions");
        assertThat(next.isEnabled()).isFalse();
        verify(sessionAudits).findSessions(secondPage);
    }

    @Test
    void emptyAuditPageShowsTheEmptyStateInsteadOfGridAndPager() {
        when(sessionAudits.findSessions(any(Pageable.class)))
                .thenAnswer(invocation -> new PageImpl<>(
                        List.of(), invocation.getArgument(0), 0));
        StaffView view = createView();

        component(view, Tabs.class, "staff-workspace-tabs").setSelectedIndex(1);

        assertThat(component(view, Grid.class, "session-audit-grid").isVisible()).isFalse();
        assertThat(component(view, Div.class, "session-pagination").isVisible()).isFalse();
        assertThat(components(view, Div.class, "empty-state")
                .filter(Component::isVisible))
                .hasSize(1);
    }

    @Test
    void selectingPvsTabLoadsTwentyIntegrationsPerPageAndCanAdvance() {
        PageRequest firstPage = PageRequest.of(0, 20);
        PageRequest secondPage = PageRequest.of(1, 20);
        when(pvsIntegrations.findIntegrations(any(Pageable.class))).thenAnswer(invocation -> {
            Pageable pageable = invocation.getArgument(0);
            if (pageable.getPageNumber() == 0) {
                return new PageImpl<>(List.of(pendingIntegration()), pageable, 25);
            }
            return new PageImpl<>(
                    IntStream.range(0, 5).mapToObj(ignored -> activeIntegration()).toList(),
                    pageable,
                    25);
        });
        StaffView view = createView();

        component(view, Tabs.class, "staff-workspace-tabs").setSelectedIndex(2);

        Grid<?> grid = component(view, Grid.class, "pvs-admin-grid");
        Div pagination = component(view, Div.class, "pvs-admin-pagination");
        Span pageLabel = component(view, Span.class, "pvs-page-label");
        Button next = component(view, Button.class, "pvs-page-next");
        assertThat(grid.isVisible()).isTrue();
        assertThat(pagination.isVisible()).isTrue();
        assertThat(pageLabel.getText()).isEqualTo("Seite 1 von 2 · 25 Schnittstellen");
        assertThat(next.isEnabled()).isTrue();
        verify(pvsIntegrations).findIntegrations(firstPage);

        next.click();

        assertThat(pageLabel.getText()).isEqualTo("Seite 2 von 2 · 25 Schnittstellen");
        assertThat(next.isEnabled()).isFalse();
        verify(pvsIntegrations).findIntegrations(secondPage);
    }

    @Test
    void pvsActionsAreStateSpecificAccessibleAndUseTheCorrectActivationContract() {
        when(pvsIntegrations.findIntegrations(any(Pageable.class))).thenAnswer(invocation ->
                new PageImpl<>(List.of(), invocation.getArgument(0), 0));
        StaffView view = createView();
        PvsIntegrationAdminView pending = pendingIntegration();
        PvsIntegrationAdminView active = activeIntegration();

        Div pendingActions = view.pvsIntegrationActions(pending);
        Button activate = component(pendingActions, Button.class, "pvs-activate-integration");
        assertThat(activate.getElement().getAttribute("aria-label"))
                .isEqualTo("PVS-Schnittstelle für Praxis am Park einmalig freischalten");
        assertThat(components(pendingActions, Button.class, "pvs-sync-integration")).isEmpty();

        Div activeActions = view.pvsIntegrationActions(active);
        Button synchronize = component(activeActions, Button.class, "pvs-sync-integration");
        assertThat(synchronize.getElement().getAttribute("aria-label"))
                .isEqualTo("PVS-Synchronisierung für Praxis am Park anstoßen");
        assertThat(components(activeActions, Button.class, "pvs-activate-integration")).isEmpty();

        assertThat(view.activatePvsIntegration(pending, null)).isTrue();
        verify(pvsIntegrations).activate(pending.id());

        PvsIntegrationAdminView livePending = integration(
                PvsIntegrationStatus.PENDING_APPROVAL, PvsIntegrationMode.LIVE, true, false);
        Dialog liveDialog = view.openPvsActivationDialog(livePending);
        TextField reference = component(liveDialog, TextField.class, "pvs-external-reference");
        assertThat(reference.isRequiredIndicatorVisible()).isTrue();
        assertThat(reference.getHelperText()).contains("keine Zugangsdaten");
        assertThat(liveDialog.getElement().getTextRecursively())
                .contains("Umgebungsvariablen")
                .contains("Secret Store");

        assertThat(view.activatePvsIntegration(livePending, "tenant-4711")).isTrue();
        verify(pvsIntegrations).activate(livePending.id(), "tenant-4711");

        PvsIntegrationAdminView switchable = integration(
                PvsIntegrationStatus.ACTIVE, PvsIntegrationMode.SIMULATION,
                false, true, true);
        Div switchableActions = view.pvsIntegrationActions(switchable);
        Button switchToLive = component(switchableActions, Button.class, "pvs-switch-live");
        assertThat(switchToLive.getElement().getAttribute("aria-label"))
                .isEqualTo("PVS-Schnittstelle für Praxis am Park auf Livebetrieb umstellen");
        Dialog switchDialog = view.openPvsLiveSwitchDialog(switchable);
        assertThat(switchDialog.getElement().getTextRecursively())
                .contains("einmalige Freischaltung")
                .contains("externe Praxisreferenz");
        assertThat(view.switchPvsIntegrationToLive(switchable.id(), "tenant-live-1")).isTrue();
        verify(pvsIntegrations).switchToLive(switchable.id(), "tenant-live-1");
    }

    @Test
    void failedAdminSyncIsNotTreatedAsSuccess() {
        UUID integrationId = UUID.randomUUID();
        Instant now = Instant.parse("2026-11-30T10:00:00Z");
        when(pvsIntegrations.synchronize(integrationId)).thenReturn(new PvsSyncReceipt(
                UUID.randomUUID(), integrationId, PvsProvider.MEDATIXX_HEALTHHUB,
                PvsIntegrationMode.SIMULATION, PvsSyncRunStatus.FAILED,
                PvsSyncTrigger.MANUAL, now.minusSeconds(3600), now,
                0, 0, 0, 0, "provider detail", now.minusSeconds(2), now));
        when(pvsIntegrations.findIntegrations(any(Pageable.class))).thenAnswer(invocation ->
                new PageImpl<>(List.of(), invocation.getArgument(0), 0));
        StaffView view = createView();

        assertThat(view.synchronizePvsIntegration(integrationId)).isFalse();
    }

    private StaffView createView() {
        UI ui = new UI();
        ui.setLocale(SupportedLanguage.GERMAN.toLocale());
        UI.setCurrent(ui);
        when(workflow.staffDemandCockpit()).thenReturn(List.of());
        when(workflow.personalSearchWorklist()).thenReturn(List.of());
        return new StaffView(workflow, sessionAudits, pvsIntegrations);
    }

    private SessionAuditView activeSession() {
        Instant startedAt = Instant.parse("2026-11-30T10:00:00Z");
        return new SessionAuditView(
                UUID.randomUUID(), "portal.mia", startedAt, startedAt,
                startedAt.plusSeconds(30), null);
    }

    private SessionAuditView endedSession() {
        Instant startedAt = Instant.parse("2026-11-30T09:00:00Z");
        return new SessionAuditView(
                UUID.randomUUID(), null, startedAt, null,
                startedAt.plusSeconds(30), startedAt.plusSeconds(60));
    }

    private PvsIntegrationAdminView pendingIntegration() {
        return integration(PvsIntegrationStatus.PENDING_APPROVAL, PvsIntegrationMode.SIMULATION, true, false);
    }

    private PvsIntegrationAdminView activeIntegration() {
        return integration(PvsIntegrationStatus.ACTIVE, PvsIntegrationMode.SIMULATION, false, true);
    }

    private PvsIntegrationAdminView integration(
            PvsIntegrationStatus status,
            PvsIntegrationMode mode,
            boolean canActivate,
            boolean canSynchronize) {
        return integration(status, mode, canActivate, canSynchronize, false);
    }

    private PvsIntegrationAdminView integration(
            PvsIntegrationStatus status,
            PvsIntegrationMode mode,
            boolean canActivate,
            boolean canSynchronize,
            boolean canSwitchToLive) {
        Instant requestedAt = Instant.parse("2026-11-30T08:00:00Z");
        boolean active = status == PvsIntegrationStatus.ACTIVE;
        return new PvsIntegrationAdminView(
                UUID.randomUUID(), UUID.randomUUID(), "praxis.park", "Praxis am Park",
                PvsProvider.MEDATIXX_HEALTHHUB, status, mode, null,
                "praxis.park", requestedAt,
                active ? "portal.mia" : null,
                active ? requestedAt.plusSeconds(600) : null,
                active ? requestedAt.plusSeconds(1200) : null,
                active ? PvsSyncRunStatus.SUCCEEDED : null,
                active ? "ok" : null,
                canActivate, canSynchronize, canSwitchToLive);
    }

    private <T extends Component> T component(Component root, Class<T> type, String className) {
        return components(root, type, className).findFirst().orElseThrow();
    }

    private <T extends Component> Stream<T> components(
            Component root, Class<T> type, String className) {
        return descendants(root)
                .filter(type::isInstance)
                .map(type::cast)
                .filter(component -> component.getClassNames().contains(className));
    }

    private Stream<Component> descendants(Component component) {
        return Stream.concat(
                Stream.of(component),
                component.getChildren().flatMap(this::descendants));
    }
}
