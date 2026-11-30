package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.domain.SupportedLanguage;
import com.kiefer.arzttermin.service.PortalWorkflowService;
import com.kiefer.arzttermin.service.SessionAuditService;
import com.kiefer.arzttermin.service.dto.SessionAuditView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.tabs.Tabs;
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
        assertThat(tabContents).hasSize(2);
        assertThat(tabContents.get(0).isVisible()).isTrue();
        assertThat(tabContents.get(1).isVisible()).isFalse();
        verify(sessionAudits, never()).findSessions(any(Pageable.class));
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

    private StaffView createView() {
        UI ui = new UI();
        ui.setLocale(SupportedLanguage.GERMAN.toLocale());
        UI.setCurrent(ui);
        when(workflow.staffDemandCockpit()).thenReturn(List.of());
        when(workflow.personalSearchWorklist()).thenReturn(List.of());
        return new StaffView(workflow, sessionAudits);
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
