package net.thevpc.ntexup.extension.openems;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OpenEMSTimestepTest {
    @Test void explicitLimitSurvivesMeshRefinementInNativeInput() {
        OpenEMSParser.OpenEMSModelInfo m = new OpenEMSParser.OpenEMSModelInfo();
        m.numberOfTimesteps = 35000;
        m.timestepsExplicit = true;
        m.meshRefinement = 4;
        assertEquals(35000, m.effectiveTimesteps());
        // Native MSL path uses the same exact limit as the XML path.
        m.sourceBoxes.add(new OpenEMSParser.OpenEMSBox(-1, -10, 0, 1, -9, 0.035, "source", "source"));
        m.substrateBoxes.add(new OpenEMSParser.OpenEMSBox(-20, -20, -1.6, 20, 20, 0, "substrate", "substrate"));
        m.antennaBoxes.add(new OpenEMSParser.OpenEMSBox(-1, -10, 0, 1, 10, 0.035, "antenna", "antenna"));
        assertEquals(35000, OpenEMSStrNTxSimulationPlan.mslDriverConfig(m).get("timesteps"));
        assertEquals(12, OpenEMSStrNTxSimulationPlan.mslDriverConfig(m).get("feed_cell"));
        m.portFeedCell = 17;
        assertEquals(17, OpenEMSStrNTxSimulationPlan.mslDriverConfig(m).get("feed_cell"));
        assertTrue(OpenEMSParser.generateOpenEMSXml(m).contains("NumberOfTimesteps=\"35000\""));
    }
    @Test void defaultLimitStillAdaptsToMesh() {
        OpenEMSParser.OpenEMSModelInfo m = new OpenEMSParser.OpenEMSModelInfo();
        m.meshRefinement = 4;
        assertEquals(200000, m.effectiveTimesteps());
    }
}
