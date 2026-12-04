package com.kiefer.arzttermin.service.pvs;

import com.kiefer.arzttermin.domain.Practice;
import com.kiefer.arzttermin.domain.PracticePvsIntegration;
import com.kiefer.arzttermin.domain.PvsIntegrationMode;
import com.kiefer.arzttermin.domain.PvsIntegrationStatus;
import com.kiefer.arzttermin.domain.PvsProvider;
import com.kiefer.arzttermin.domain.PvsSyncRunStatus;
import com.kiefer.arzttermin.domain.PvsSyncTrigger;
import com.kiefer.arzttermin.repository.PracticePvsIntegrationRepository;
import com.kiefer.arzttermin.repository.PracticeRepository;
import com.kiefer.arzttermin.service.CurrentActor;
import com.kiefer.arzttermin.service.PortalException;
import com.kiefer.arzttermin.service.PracticeAccess;
import com.kiefer.arzttermin.service.pvs.dto.PvsIntegrationView;
import com.kiefer.arzttermin.service.pvs.dto.PvsSyncReceipt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PvsIntegrationServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-30T12:00:00Z");

    @Mock
    private PracticePvsIntegrationRepository integrations;
    @Mock
    private PracticeRepository practices;
    @Mock
    private PvsConnectorRegistry connectors;
    @Mock
    private PvsSyncTransactionCoordinator syncTransactions;
    @Mock
    private CurrentActor currentActor;
    @Mock
    private PracticeAccess practiceAccess;

    private PvsIntegrationProperties properties;
    private PvsIntegrationService service;

    @BeforeEach
    void setUp() {
        properties = new PvsIntegrationProperties();
        service = new PvsIntegrationService(
                integrations,
                practices,
                connectors,
                syncTransactions,
                properties,
                currentActor,
                practiceAccess,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void practiceRequestsAProviderInSimulationWithDerivedDemoReference() {
        UUID practiceId = UUID.randomUUID();
        Practice practice = org.mockito.Mockito.mock(Practice.class);
        when(practice.getId()).thenReturn(practiceId);
        when(currentActor.username()).thenReturn("praxis.demo");
        when(practiceAccess.requirePracticeConfigurationId()).thenReturn(practiceId);
        when(practices.findByIdForUpdate(practiceId)).thenReturn(Optional.of(practice));
        when(integrations.findByPracticeIdForUpdate(practiceId))
                .thenReturn(Optional.empty());
        when(integrations.save(any(PracticePvsIntegration.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PvsIntegrationView result = service.requestActivation(PvsProvider.MEDATIXX_HEALTHHUB);

        assertThat(result.provider()).isEqualTo(PvsProvider.MEDATIXX_HEALTHHUB);
        assertThat(result.status()).isEqualTo(PvsIntegrationStatus.PENDING_APPROVAL);
        assertThat(result.mode()).isEqualTo(PvsIntegrationMode.SIMULATION);
        ArgumentCaptor<PracticePvsIntegration> captor =
                ArgumentCaptor.forClass(PracticePvsIntegration.class);
        verify(integrations).save(captor.capture());
        assertThat(captor.getValue().getExternalPracticeReference())
                .isEqualTo("DEMO-" + practiceId);
    }

    @Test
    void viewsKeepPersistedModeAfterGlobalFlagChanges() {
        UUID practiceId = UUID.randomUUID();
        PracticePvsIntegration integration = org.mockito.Mockito.mock(PracticePvsIntegration.class);
        when(practiceAccess.requirePracticeId()).thenReturn(practiceId);
        when(integrations.findByPractice_Id(practiceId))
                .thenReturn(Optional.of(integration));
        when(integration.getMode()).thenReturn(PvsIntegrationMode.SIMULATION);
        when(integration.getStatus()).thenReturn(PvsIntegrationStatus.ACTIVE);
        properties.setLiveEnabled(true);

        PvsIntegrationView result = service.ownIntegration().orElseThrow();

        assertThat(result.mode()).isEqualTo(PvsIntegrationMode.SIMULATION);
    }

    @Test
    void repeatedIdenticalPendingRequestIsIdempotent() {
        UUID practiceId = UUID.randomUUID();
        Instant firstRequest = NOW.minusSeconds(120);
        Practice practice = org.mockito.Mockito.mock(Practice.class);
        when(practice.getId()).thenReturn(practiceId);
        PracticePvsIntegration integration = new PracticePvsIntegration(
                practice,
                PvsProvider.TOMEDO_PRO,
                PvsIntegrationMode.SIMULATION,
                "DEMO-" + practiceId,
                "praxis.demo",
                firstRequest);
        when(currentActor.username()).thenReturn("praxis.demo");
        when(practiceAccess.requirePracticeConfigurationId()).thenReturn(practiceId);
        when(practices.findByIdForUpdate(practiceId)).thenReturn(Optional.of(practice));
        when(integrations.findByPracticeIdForUpdate(practiceId))
                .thenReturn(Optional.of(integration));

        PvsIntegrationView result = service.requestActivation(PvsProvider.TOMEDO_PRO);

        assertThat(result.requestedAt()).isEqualTo(firstRequest);
        assertThat(integration.getRequestedBy()).isEqualTo("praxis.demo");
        verify(integrations, never()).save(any());
    }

    @Test
    void liveActivationRequiresProviderRolloutGateBeforeMutatingDomain() {
        UUID integrationId = UUID.randomUUID();
        PracticePvsIntegration integration = org.mockito.Mockito.mock(PracticePvsIntegration.class);
        when(integrations.findByIdForUpdate(integrationId)).thenReturn(Optional.of(integration));
        when(integration.getStatus()).thenReturn(PvsIntegrationStatus.PENDING_APPROVAL);
        when(integration.getProvider()).thenReturn(PvsProvider.MEDATIXX_HEALTHHUB);
        when(integration.getMode()).thenReturn(PvsIntegrationMode.LIVE);
        properties.setLiveEnabled(true);

        assertThatThrownBy(() -> service.activate(integrationId, "tenant-42"))
                .isInstanceOf(PortalException.class)
                .hasMessageContaining("noch nicht freigeschaltet");
        verify(integration, never()).activate(any(), any(), any(), any());
        verifyNoInteractions(currentActor);
    }

    @Test
    void connectorFailureIsReturnedAndPersistedAsFailedReceiptWithoutRethrow() {
        PreparedPvsSync prepared = preparedSync();
        PvsConnector connector = org.mockito.Mockito.mock(PvsConnector.class);
        PvsSyncReceipt failed = receipt(PvsSyncRunStatus.FAILED);
        when(currentActor.username()).thenReturn("praxis.demo");
        UUID practiceId = prepared.request().practiceId();
        when(practiceAccess.requirePracticeId()).thenReturn(practiceId);
        when(syncTransactions.prepareOwn(practiceId, "praxis.demo")).thenReturn(prepared);
        when(connectors.require(prepared.request().provider(), prepared.request().mode()))
                .thenReturn(connector);
        when(connector.synchronize(prepared.request()))
                .thenThrow(new PvsConnectorException(PvsConnectorFailure.GATEWAY_NOT_CONFIGURED));
        when(syncTransactions.fail(
                prepared,
                PvsConnectorFailure.GATEWAY_NOT_CONFIGURED.safeMessage())).thenReturn(failed);

        assertThat(service.synchronizeOwn()).isSameAs(failed);
        verify(syncTransactions).fail(
                prepared,
                PvsConnectorFailure.GATEWAY_NOT_CONFIGURED.safeMessage());
    }

    @Test
    void staffCanSwitchActiveSimulationToLiveWithoutRewritingActivationAudit() {
        UUID integrationId = UUID.randomUUID();
        PracticePvsIntegration integration = org.mockito.Mockito.mock(PracticePvsIntegration.class);
        Practice practice = org.mockito.Mockito.mock(Practice.class);
        when(integrations.findByIdForUpdate(integrationId)).thenReturn(Optional.of(integration));
        when(integration.getStatus()).thenReturn(PvsIntegrationStatus.ACTIVE);
        when(integration.getMode()).thenReturn(PvsIntegrationMode.SIMULATION);
        when(integration.getProvider()).thenReturn(PvsProvider.MEDATIXX_HEALTHHUB);
        when(integration.getPractice()).thenReturn(practice);
        when(currentActor.username()).thenReturn("portal.mia");
        properties.setLiveEnabled(true);
        properties.setMedatixxHealthhubEnabled(true);

        var result = service.switchToLive(integrationId, "tenant-42");

        verify(integration).switchMode(
                PvsIntegrationMode.LIVE, "tenant-42", "portal.mia", NOW);
        verify(integration, never()).activate(any(), any(), any(), any());
        assertThat(result.canSwitchToLive()).isTrue();
    }

    @Test
    void liveSwitchRequiresGlobalAndProviderGates() {
        UUID integrationId = UUID.randomUUID();
        PracticePvsIntegration integration = org.mockito.Mockito.mock(PracticePvsIntegration.class);
        when(integrations.findByIdForUpdate(integrationId)).thenReturn(Optional.of(integration));
        when(integration.getStatus()).thenReturn(PvsIntegrationStatus.ACTIVE);
        when(integration.getMode()).thenReturn(PvsIntegrationMode.SIMULATION);
        when(integration.getProvider()).thenReturn(PvsProvider.TOMEDO_PRO);

        assertThatThrownBy(() -> service.switchToLive(integrationId, "practice-7"))
                .isInstanceOf(PortalException.class)
                .hasMessageContaining("globale");

        properties.setLiveEnabled(true);
        assertThatThrownBy(() -> service.switchToLive(integrationId, "practice-7"))
                .isInstanceOf(PortalException.class)
                .hasMessageContaining("nicht freigeschaltet");
        verify(integration, never()).switchMode(any(), any(), any(), any());
    }

    @Test
    void repeatedLiveSwitchIsIdempotentEvenWithoutReference() {
        UUID integrationId = UUID.randomUUID();
        PracticePvsIntegration integration = org.mockito.Mockito.mock(PracticePvsIntegration.class);
        Practice practice = org.mockito.Mockito.mock(Practice.class);
        when(integrations.findByIdForUpdate(integrationId)).thenReturn(Optional.of(integration));
        when(integration.getStatus()).thenReturn(PvsIntegrationStatus.ACTIVE);
        when(integration.getMode()).thenReturn(PvsIntegrationMode.LIVE);
        when(integration.getPractice()).thenReturn(practice);

        var result = service.switchToLive(integrationId, null);

        assertThat(result.mode()).isEqualTo(PvsIntegrationMode.LIVE);
        verify(integration, never()).switchMode(any(), any(), any(), any());
        verifyNoInteractions(currentActor);
    }

    @Test
    void arbitraryProviderExceptionDetailsAreNeverWrittenToAudit() {
        UUID integrationId = UUID.randomUUID();
        PreparedPvsSync prepared = preparedSync();
        PvsConnector connector = org.mockito.Mockito.mock(PvsConnector.class);
        PvsSyncReceipt failed = receipt(PvsSyncRunStatus.FAILED);
        when(currentActor.username()).thenReturn("portal.mia");
        when(syncTransactions.prepare(integrationId, "portal.mia")).thenReturn(prepared);
        when(connectors.require(prepared.request().provider(), prepared.request().mode()))
                .thenReturn(connector);
        when(connector.synchronize(prepared.request()))
                .thenThrow(new IllegalStateException("Bearer highly-secret-token"));
        when(syncTransactions.fail(
                prepared,
                "Die PVS-Synchronisierung ist technisch fehlgeschlagen."))
                .thenReturn(failed);

        assertThat(service.synchronize(integrationId)).isSameAs(failed);
        verify(syncTransactions).fail(
                prepared,
                "Die PVS-Synchronisierung ist technisch fehlgeschlagen.");
    }

    @Test
    void rejectsUnpagedAndOversizedAdminQueries() {
        assertThatThrownBy(() -> service.findIntegrations(Pageable.unpaged()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.findIntegrations(PageRequest.of(0, 101)))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(integrations);
    }

    @Test
    void publicOperationsDeclarePracticeAndStaffRoleBoundaries() throws Exception {
        assertThat(preAuthorize("ownIntegration").value()).isEqualTo("hasRole('PRACTICE')");
        assertThat(preAuthorize("requestActivation", PvsProvider.class).value())
                .isEqualTo("hasRole('PRACTICE')");
        assertThat(preAuthorize("synchronizeOwn").value()).isEqualTo("hasRole('PRACTICE')");
        assertThat(preAuthorize("findIntegrations", Pageable.class).value())
                .isEqualTo("hasRole('STAFF')");
        assertThat(preAuthorize("activate", UUID.class).value()).isEqualTo("hasRole('STAFF')");
        assertThat(preAuthorize("switchToLive", UUID.class, String.class).value())
                .isEqualTo("hasRole('STAFF')");
        assertThat(preAuthorize("synchronize", UUID.class).value()).isEqualTo("hasRole('STAFF')");
    }

    private static PreparedPvsSync preparedSync() {
        UUID integrationId = UUID.randomUUID();
        UUID runId = UUID.randomUUID();
        Instant until = NOW.plusSeconds(3600);
        return new PreparedPvsSync(
                integrationId,
                runId,
                new PvsSyncRequest(
                        integrationId,
                        UUID.randomUUID(),
                        "praxis.demo",
                        "DEMO-practice",
                        PvsProvider.TOMEDO_PRO,
                        PvsIntegrationMode.SIMULATION,
                        PvsSyncTrigger.INITIAL_IMPORT,
                        NOW,
                        until));
    }

    private static PvsSyncReceipt receipt(PvsSyncRunStatus status) {
        return new PvsSyncReceipt(
                UUID.randomUUID(),
                UUID.randomUUID(),
                PvsProvider.TOMEDO_PRO,
                PvsIntegrationMode.SIMULATION,
                status,
                PvsSyncTrigger.INITIAL_IMPORT,
                NOW,
                NOW.plusSeconds(3600),
                0,
                0,
                0,
                0,
                "result",
                NOW,
                NOW);
    }

    private static PreAuthorize preAuthorize(String method, Class<?>... parameterTypes)
            throws NoSuchMethodException {
        return PvsIntegrationService.class.getMethod(method, parameterTypes)
                .getAnnotation(PreAuthorize.class);
    }
}
