package com.kiefer.arzttermin.service.pvs;

/**
 * Deployment-owned bridge to the medatixx HealthHub.
 *
 * <p>The public application deliberately does not prescribe an endpoint,
 * authentication flow or credential shape. A production deployment supplies
 * an implementation backed by its approved medatixx contract and secret
 * store. Implementations must enforce a hard request timeout no greater than
 * {@link PvsSyncRequest#timeout()} and must not include credentials, access
 * tokens or patient data in results or errors. The orchestration layer still
 * discards all free-form gateway messages at its trust boundary. Appointments
 * are returned only as normalized {@link PvsAppointmentSnapshot} values inside
 * {@link PvsSyncResult}; patient names and notes are not part of that contract.</p>
 */
public interface MedatixxHealthHubGateway {

    boolean isConfigured();

    PvsSyncResult synchronize(PvsSyncRequest request);
}
