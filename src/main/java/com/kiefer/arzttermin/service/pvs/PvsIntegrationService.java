package com.kiefer.arzttermin.service.pvs;

import com.kiefer.arzttermin.domain.Practice;
import com.kiefer.arzttermin.domain.PracticePvsIntegration;
import com.kiefer.arzttermin.domain.PvsIntegrationMode;
import com.kiefer.arzttermin.domain.PvsIntegrationStatus;
import com.kiefer.arzttermin.domain.PvsProvider;
import com.kiefer.arzttermin.repository.PracticePvsIntegrationRepository;
import com.kiefer.arzttermin.repository.PracticeRepository;
import com.kiefer.arzttermin.service.CurrentActor;
import com.kiefer.arzttermin.service.PortalException;
import com.kiefer.arzttermin.service.PracticeAccess;
import com.kiefer.arzttermin.service.pvs.dto.PvsIntegrationAdminView;
import com.kiefer.arzttermin.service.pvs.dto.PvsIntegrationView;
import com.kiefer.arzttermin.service.pvs.dto.PvsSyncReceipt;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
public class PvsIntegrationService {
    private static final int MAX_PAGE_SIZE = 100;

    private final PracticePvsIntegrationRepository integrations;
    private final PracticeRepository practices;
    private final PvsConnectorRegistry connectors;
    private final PvsSyncTransactionCoordinator syncTransactions;
    private final PvsIntegrationProperties properties;
    private final CurrentActor currentActor;
    private final PracticeAccess practiceAccess;
    private final Clock clock;

    public PvsIntegrationService(
            PracticePvsIntegrationRepository integrations,
            PracticeRepository practices,
            PvsConnectorRegistry connectors,
            PvsSyncTransactionCoordinator syncTransactions,
            PvsIntegrationProperties properties,
            CurrentActor currentActor,
            PracticeAccess practiceAccess,
            Clock clock) {
        this.integrations = integrations;
        this.practices = practices;
        this.connectors = connectors;
        this.syncTransactions = syncTransactions;
        this.properties = properties;
        this.currentActor = currentActor;
        this.practiceAccess = practiceAccess;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('PRACTICE')")
    public Optional<PvsIntegrationView> ownIntegration() {
        return integrations.findByPractice_Id(practiceAccess.requirePracticeId())
                .map(this::toView);
    }

    @PreAuthorize("hasRole('PRACTICE')")
    public boolean canRequestActivation() {
        return practiceAccess.canConfigurePractice();
    }

    @Transactional
    @PreAuthorize("hasRole('PRACTICE')")
    public PvsIntegrationView requestActivation(PvsProvider provider) {
        PvsProvider requestedProvider = Objects.requireNonNull(provider, "provider");
        String actor = currentActor.username();
        UUID practiceId = practiceAccess.requirePracticeConfigurationId();
        Practice practice = practices.findByIdForUpdate(practiceId)
                .orElseThrow(() -> new PortalException("Für dieses Praxiskonto fehlt die Praxis."));
        Instant now = Instant.now(clock);
        PvsIntegrationMode mode = effectiveMode();
        String externalReference = mode == PvsIntegrationMode.SIMULATION
                ? demoReference(practice)
                : null;

        PracticePvsIntegration integration = integrations
                .findByPracticeIdForUpdate(practiceId)
                .orElse(null);
        if (integration == null) {
            integration = integrations.save(new PracticePvsIntegration(
                    practice,
                    requestedProvider,
                    mode,
                    externalReference,
                    actor,
                    now));
        } else if (integration.getStatus() == PvsIntegrationStatus.PENDING_APPROVAL) {
            if (integration.getProvider() != requestedProvider) {
                throw new PortalException(
                        "Der PVS-Anbieter kann nach dem Antrag nicht mehr geändert werden.");
            }
            integration.changePendingRequest(
                    requestedProvider,
                    mode,
                    externalReference,
                    actor,
                    now);
        } else if (integration.getStatus() == PvsIntegrationStatus.ACTIVE
                && integration.getProvider() == requestedProvider) {
            return toView(integration);
        } else {
            throw new PortalException(
                    "Eine bereits aktivierte oder gesperrte PVS-Integration kann nicht erneut beantragt werden.");
        }
        return toView(integration);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('STAFF')")
    public Page<PvsIntegrationAdminView> findIntegrations(Pageable pageable) {
        Pageable normalized = normalizePage(pageable);
        return integrations.findAllByOrderByRequestedAtDescIdDesc(normalized)
                .map(this::toAdminView);
    }

    @Transactional
    @PreAuthorize("hasRole('STAFF')")
    public PvsIntegrationAdminView activate(UUID integrationId) {
        return activateLocked(integrationId, null);
    }

    @Transactional
    @PreAuthorize("hasRole('STAFF')")
    public PvsIntegrationAdminView activate(
            UUID integrationId,
            String externalPracticeReference) {
        return activateLocked(integrationId, externalPracticeReference);
    }

    @Transactional
    @PreAuthorize("hasRole('STAFF')")
    public PvsIntegrationAdminView switchToLive(
            UUID integrationId,
            String externalPracticeReference) {
        PracticePvsIntegration integration = integrations
                .findByIdForUpdate(Objects.requireNonNull(integrationId, "integrationId"))
                .orElseThrow(() -> new PortalException("Die PVS-Integration wurde nicht gefunden."));
        if (integration.getStatus() != PvsIntegrationStatus.ACTIVE) {
            throw new PortalException(
                    "Nur eine aktive PVS-Integration kann auf Livebetrieb umgestellt werden.");
        }
        if (integration.getMode() == PvsIntegrationMode.LIVE) {
            return toAdminView(integration);
        }
        if (!properties.isLiveEnabled()) {
            throw new PortalException("Der globale PVS-Livebetrieb ist noch nicht aktiviert.");
        }
        if (!properties.isProviderEnabled(integration.getProvider())) {
            throw new PortalException(
                    "Der gewählte PVS-Anbieter ist für den Livebetrieb noch nicht freigeschaltet.");
        }
        if (externalPracticeReference == null || externalPracticeReference.isBlank()) {
            throw new PortalException(
                    "Für die Live-Umstellung ist die externe Praxisreferenz erforderlich.");
        }
        ensureExternalReferenceAvailable(integration, externalPracticeReference);
        try {
            integration.switchMode(
                    PvsIntegrationMode.LIVE,
                    externalPracticeReference,
                    currentActor.username(),
                    Instant.now(clock));
            integrations.flush();
        } catch (DataIntegrityViolationException exception) {
            throw new PortalException(
                    "Diese externe Praxisreferenz ist bereits einer anderen Praxis zugeordnet.");
        } catch (IllegalArgumentException | IllegalStateException exception) {
            throw new PortalException("Die PVS-Integration kann nicht auf Livebetrieb umgestellt werden: "
                    + exception.getMessage());
        }
        return toAdminView(integration);
    }

    @PreAuthorize("hasRole('PRACTICE')")
    public PvsSyncReceipt synchronizeOwn() {
        PreparedPvsSync prepared = syncTransactions.prepareOwn(
                practiceAccess.requirePracticeId(), currentActor.username());
        return invokeConnector(prepared);
    }

    @PreAuthorize("hasRole('STAFF')")
    public PvsSyncReceipt synchronize(UUID integrationId) {
        PreparedPvsSync prepared = syncTransactions.prepare(
                Objects.requireNonNull(integrationId, "integrationId"),
                currentActor.username());
        return invokeConnector(prepared);
    }

    private PvsIntegrationAdminView activateLocked(
            UUID integrationId,
            String externalPracticeReference) {
        PracticePvsIntegration integration = integrations
                .findByIdForUpdate(Objects.requireNonNull(integrationId, "integrationId"))
                .orElseThrow(() -> new PortalException("Die PVS-Integration wurde nicht gefunden."));
        PvsIntegrationMode mode = integration.getMode();
        if (integration.getStatus() != PvsIntegrationStatus.ACTIVE
                && mode == PvsIntegrationMode.LIVE
                && !properties.isLiveEnabled()) {
            throw new PortalException("Der globale PVS-Livebetrieb ist nicht aktiviert.");
        }
        if (integration.getStatus() != PvsIntegrationStatus.ACTIVE
                && mode == PvsIntegrationMode.LIVE
                && !properties.isProviderEnabled(integration.getProvider())) {
            throw new PortalException(
                    "Der gewählte PVS-Anbieter ist für den Livebetrieb noch nicht freigeschaltet.");
        }
        if (integration.getStatus() != PvsIntegrationStatus.ACTIVE
                && mode == PvsIntegrationMode.LIVE
                && (externalPracticeReference == null || externalPracticeReference.isBlank())) {
            throw new PortalException(
                    "Für die Live-Aktivierung ist die externe Praxisreferenz erforderlich.");
        }
        if (integration.getStatus() != PvsIntegrationStatus.ACTIVE
                && mode == PvsIntegrationMode.LIVE) {
            ensureExternalReferenceAvailable(integration, externalPracticeReference);
        }
        try {
            integration.activate(
                    currentActor.username(),
                    Instant.now(clock),
                    mode,
                    mode == PvsIntegrationMode.SIMULATION ? null : externalPracticeReference);
            integrations.flush();
        } catch (DataIntegrityViolationException exception) {
            throw new PortalException(
                    "Diese externe Praxisreferenz ist bereits einer anderen Praxis zugeordnet.");
        } catch (IllegalArgumentException | IllegalStateException exception) {
            throw new PortalException("Die PVS-Integration kann nicht aktiviert werden: "
                    + exception.getMessage());
        }
        return toAdminView(integration);
    }

    private void ensureExternalReferenceAvailable(
            PracticePvsIntegration integration,
            String externalPracticeReference) {
        if (integrations.existsByProviderAndExternalPracticeReferenceAndIdNot(
                integration.getProvider(), externalPracticeReference.trim(), integration.getId())) {
            throw new PortalException(
                    "Diese externe Praxisreferenz ist bereits einer anderen Praxis zugeordnet.");
        }
    }

    private PvsSyncReceipt invokeConnector(PreparedPvsSync prepared) {
        try {
            PvsSyncResult result = connectors
                    .require(prepared.request().provider(), prepared.request().mode())
                    .synchronize(prepared.request());
            return syncTransactions.complete(
                    prepared,
                    operatorSafeResult(Objects.requireNonNull(result, "sync result"), prepared));
        } catch (PvsConnectorException exception) {
            return syncTransactions.fail(prepared, exception.safeMessage());
        } catch (RuntimeException exception) {
            // Never persist arbitrary provider exception text: it may contain credentials or patient data.
            return syncTransactions.fail(
                    prepared,
                    "Die PVS-Synchronisierung ist technisch fehlgeschlagen.");
        }
    }

    private PvsIntegrationMode effectiveMode() {
        return properties.isLiveEnabled() ? PvsIntegrationMode.LIVE : PvsIntegrationMode.SIMULATION;
    }

    private PvsIntegrationView toView(PracticePvsIntegration integration) {
        boolean active = integration.getStatus() == PvsIntegrationStatus.ACTIVE;
        return new PvsIntegrationView(
                integration.getId(),
                integration.getProvider(),
                integration.getStatus(),
                integration.getMode(),
                integration.getRequestedAt(),
                integration.getActivatedAt(),
                integration.getLastSyncAt(),
                integration.getLastSyncStatus(),
                integration.getLastSyncMessage(),
                integration.getStatus() == PvsIntegrationStatus.PENDING_APPROVAL,
                active);
    }

    private PvsIntegrationAdminView toAdminView(PracticePvsIntegration integration) {
        Practice practice = integration.getPractice();
        boolean active = integration.getStatus() == PvsIntegrationStatus.ACTIVE;
        return new PvsIntegrationAdminView(
                integration.getId(),
                practice.getId(),
                practice.getUsername(),
                practice.getName(),
                integration.getProvider(),
                integration.getStatus(),
                integration.getMode(),
                integration.getExternalPracticeReference(),
                integration.getRequestedBy(),
                integration.getRequestedAt(),
                integration.getActivatedBy(),
                integration.getActivatedAt(),
                integration.getLastSyncAt(),
                integration.getLastSyncStatus(),
                integration.getLastSyncMessage(),
                integration.getStatus() == PvsIntegrationStatus.PENDING_APPROVAL,
                active,
                active
                        && integration.getMode() == PvsIntegrationMode.SIMULATION
                        && properties.isLiveEnabled()
                        && properties.isProviderEnabled(integration.getProvider()));
    }

    private static Pageable normalizePage(Pageable pageable) {
        Objects.requireNonNull(pageable, "pageable");
        if (pageable.isUnpaged()) {
            throw new IllegalArgumentException("pageable must be paged");
        }
        if (pageable.getPageSize() < 1 || pageable.getPageSize() > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException(
                    "page size must be between 1 and " + MAX_PAGE_SIZE);
        }
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
    }

    private static String demoReference(Practice practice) {
        if (practice.getId() == null) {
            throw new IllegalStateException("A persisted practice is required");
        }
        return "DEMO-" + practice.getId();
    }

    private static PvsSyncResult operatorSafeResult(
            PvsSyncResult result,
            PreparedPvsSync prepared) {
        String message = prepared.request().mode() == PvsIntegrationMode.SIMULATION
                ? "PVS-Simulationslauf erfolgreich abgeschlossen."
                : "PVS-Live-Synchronisierung erfolgreich abgeschlossen.";
        return new PvsSyncResult(
                result.discoveredCount(),
                result.importedCount(),
                result.updatedCount(),
                result.skippedCount(),
                result.conflictCount(),
                message,
                result.appointments());
    }
}
