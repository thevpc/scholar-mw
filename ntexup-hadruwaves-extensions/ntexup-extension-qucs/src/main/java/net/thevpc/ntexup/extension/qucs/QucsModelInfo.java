package net.thevpc.ntexup.extension.qucs;

import net.thevpc.ntexup.api.document.node.NTxNode;
import net.thevpc.ntexup.api.eval.NTxResolutionContext;

public class QucsModelInfo {

    public static class QucsBox {
        public double x1, y1, z1;
        public double x2, y2, z2;
        public String name;
        public String type;
        public boolean isPatch = false;

        public QucsBox(double x1, double y1, double z1, double x2, double y2, double z2, String name, String type) {
            this.x1 = Math.min(x1, x2);
            this.y1 = Math.min(y1, y2);
            this.z1 = Math.min(z1, z2);
            this.x2 = Math.max(x1, x2);
            this.y2 = Math.max(y1, y2);
            this.z2 = Math.max(z1, z2);
            this.name = name;
            this.type = type;
        }

        public double xMin() { return x1; }
        public double xMax() { return x2; }
        public double yMin() { return y1; }
        public double yMax() { return y2; }
        public double zMin() { return z1; }
        public double zMax() { return z2; }
        public double width() { return x2 - x1; }
        public double length() { return y2 - y1; }
        public double height() { return z2 - z1; }
    }

    /** Container memory cap in Docker syntax (the memory: option), or null for the machine default. */
    public String memory;
    /** Docker CPU quota; overrides NTX_SOLVER_CPUS when specified in .ntx. */
    public String cpus;

    public double frequency = 3.4e9;
    public double epsilonR = 4.4;
    public double lossTangent = 0.02;
    public double z0Ref = 50.0;
    /** conductor:{rho, thickness, roughness}; unset fields keep the circuit model's defaults */
    public net.thevpc.ntexup.extension.mwsimulator.NTxConductorOptions conductor;
    /** MLIN DispModel and Model; null = Kirschning and Hammerstad */
    public String dispModel;
    public String model;
    /** Frequencies qucsator solves, the rest is interpolated; 0 = the default of 41. */
    public int solvePoints = 0;
    /** Hz, the solved band; 0 = the defaults of 0.8 and 1.2 times the frequency. */
    public double solveFrom = 0;
    public double solveTo = 0;
    public String dockerImage = QucsProvisioner.DEFAULT_DOCKER_IMAGE;
    public String geometryId;
    public NTxNode sceneNode;
    public NTxResolutionContext resolutionContext;

    public java.util.List<QucsBox> groundBoxes = new java.util.ArrayList<>();
    public java.util.List<QucsBox> substrateBoxes = new java.util.ArrayList<>();
    public java.util.List<QucsBox> antennaBoxes = new java.util.ArrayList<>();
    public java.util.List<QucsBox> sourceBoxes = new java.util.ArrayList<>();
}
