package com.kiefer.arzttermin.service.pvs;

import com.kiefer.arzttermin.domain.PvsProvider;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "terminradar.pvs")
public class PvsIntegrationProperties {
    private boolean liveEnabled;
    private boolean medatixxHealthhubEnabled;
    private boolean tomedoProEnabled;
    private int syncTimeoutMinutes = 10;
    private int requestTimeoutSeconds = 30;

    public boolean isLiveEnabled() {
        return liveEnabled;
    }

    public void setLiveEnabled(boolean liveEnabled) {
        this.liveEnabled = liveEnabled;
    }

    public boolean isMedatixxHealthhubEnabled() {
        return medatixxHealthhubEnabled;
    }

    public void setMedatixxHealthhubEnabled(boolean medatixxHealthhubEnabled) {
        this.medatixxHealthhubEnabled = medatixxHealthhubEnabled;
    }

    public boolean isTomedoProEnabled() {
        return tomedoProEnabled;
    }

    public void setTomedoProEnabled(boolean tomedoProEnabled) {
        this.tomedoProEnabled = tomedoProEnabled;
    }

    public int getSyncTimeoutMinutes() {
        return syncTimeoutMinutes;
    }

    public void setSyncTimeoutMinutes(int syncTimeoutMinutes) {
        if (syncTimeoutMinutes < 1 || syncTimeoutMinutes > 1_440) {
            throw new IllegalArgumentException("syncTimeoutMinutes must be between 1 and 1440");
        }
        this.syncTimeoutMinutes = syncTimeoutMinutes;
    }

    public int getRequestTimeoutSeconds() {
        return requestTimeoutSeconds;
    }

    public void setRequestTimeoutSeconds(int requestTimeoutSeconds) {
        if (requestTimeoutSeconds < 1 || requestTimeoutSeconds > 300) {
            throw new IllegalArgumentException("requestTimeoutSeconds must be between 1 and 300");
        }
        this.requestTimeoutSeconds = requestTimeoutSeconds;
    }

    public boolean isProviderEnabled(PvsProvider provider) {
        return switch (provider) {
            case MEDATIXX_HEALTHHUB -> medatixxHealthhubEnabled;
            case TOMEDO_PRO -> tomedoProEnabled;
        };
    }
}
