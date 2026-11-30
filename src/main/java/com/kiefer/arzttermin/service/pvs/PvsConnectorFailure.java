package com.kiefer.arzttermin.service.pvs;

/** Fixed operator-safe failures; no provider payload is carried in audit messages. */
public enum PvsConnectorFailure {
    CONNECTOR_NOT_REGISTERED("Für diese Anbieter-/Modus-Kombination ist kein PVS-Connector registriert."),
    GLOBAL_LIVE_DISABLED("Der globale PVS-Livebetrieb ist nicht aktiviert."),
    PROVIDER_NOT_ENABLED("Der gewählte PVS-Anbieter ist für diese Umgebung nicht freigeschaltet."),
    GATEWAY_NOT_CONFIGURED("Der PVS-Gateway ist für diese Umgebung nicht konfiguriert."),
    EXTERNAL_REFERENCE_MISSING("Für den Live-Sync fehlt die externe Praxisreferenz."),
    GATEWAY_REQUEST_FAILED("Die Anfrage an den PVS-Gateway ist technisch fehlgeschlagen."),
    TECHNICAL_FAILURE("Die PVS-Synchronisierung ist technisch fehlgeschlagen.");

    private final String safeMessage;

    PvsConnectorFailure(String safeMessage) {
        this.safeMessage = safeMessage;
    }

    public String safeMessage() {
        return safeMessage;
    }
}
