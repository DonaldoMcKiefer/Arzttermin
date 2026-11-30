package com.kiefer.arzttermin.service.pvs;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class PvsGatewayConfiguration {

    @Bean
    @ConditionalOnMissingBean(MedatixxHealthHubGateway.class)
    MedatixxHealthHubGateway unconfiguredMedatixxHealthHubGateway() {
        return new MedatixxHealthHubGateway() {
            @Override
            public boolean isConfigured() {
                return false;
            }

            @Override
            public PvsSyncResult synchronize(PvsSyncRequest request) {
                throw new PvsConnectorException(PvsConnectorFailure.GATEWAY_NOT_CONFIGURED);
            }
        };
    }

    @Bean
    @ConditionalOnMissingBean(TomedoProGateway.class)
    TomedoProGateway unconfiguredTomedoProGateway() {
        return new TomedoProGateway() {
            @Override
            public boolean isConfigured() {
                return false;
            }

            @Override
            public PvsSyncResult synchronize(PvsSyncRequest request) {
                throw new PvsConnectorException(PvsConnectorFailure.GATEWAY_NOT_CONFIGURED);
            }
        };
    }
}
