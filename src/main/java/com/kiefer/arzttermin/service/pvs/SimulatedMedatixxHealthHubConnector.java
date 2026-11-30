package com.kiefer.arzttermin.service.pvs;

import com.kiefer.arzttermin.domain.PvsProvider;
import org.springframework.stereotype.Component;

@Component
public class SimulatedMedatixxHealthHubConnector extends AbstractSimulatedPvsConnector {

    @Override
    public PvsProvider provider() {
        return PvsProvider.MEDATIXX_HEALTHHUB;
    }
}
