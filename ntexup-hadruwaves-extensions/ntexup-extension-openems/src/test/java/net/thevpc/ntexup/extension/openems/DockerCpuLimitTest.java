package net.thevpc.ntexup.extension.openems;

import net.thevpc.ntexup.extension.mwsimulator.NTxDockerProvisioner;
import net.thevpc.ntexup.extension.mwsimulator.NTxSolverCost;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DockerCpuLimitTest {
    @Test void solverOptionOverridesEnvironmentOrDefault() {
        NTxSolverCost cost = NTxSolverCost.begin("cpu-limit-test").cpuLimit("2.5");
        try {
            assertEquals("2.5", NTxDockerProvisioner.cpuLimit(cost));
        } finally {
            NTxSolverCost.finish("cpu-limit-test");
        }
    }

    @Test void rejectsInvalidQuotas() {
        assertEquals("4", NTxDockerProvisioner.parseCpuLimit("OpenEMS", "4.0"));
        assertEquals("0.5", NTxDockerProvisioner.parseCpuLimit("OpenEMS", "0.5"));
        for (String value : new String[]{"0", "-1", "NaN", "1x"}) {
            assertThrows(IllegalArgumentException.class,
                    () -> NTxDockerProvisioner.parseCpuLimit("OpenEMS", value));
        }
    }
}
