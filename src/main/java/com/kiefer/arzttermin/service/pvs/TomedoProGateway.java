package com.kiefer.arzttermin.service.pvs;

/**
 * Deployment-owned bridge to a contractually approved tomedo Pro interface.
 * Credentials and provider-specific authentication stay in the deployment's
 * secret store and gateway implementation, never in portal DTOs or the DB.
 * Implementations must enforce a hard timeout no greater than
 * {@link PvsSyncRequest#timeout()} and map appointments to
 * {@link PvsAppointmentSnapshot} without patient names, contact data, or notes.
 */
public interface TomedoProGateway {

    boolean isConfigured();

    PvsSyncResult synchronize(PvsSyncRequest request);
}
