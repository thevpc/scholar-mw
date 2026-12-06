package net.thevpc.ntexup.extension.qucs;

import net.thevpc.ntexup.extension.mwsimulator.NTxDockerProvisioner;
import net.thevpc.ntexup.api.document.node.NTxNode;
import net.thevpc.ntexup.api.eval.NTxFunctionArg;
import net.thevpc.ntexup.api.eval.NTxFunctionCallContext;
import net.thevpc.ntexup.api.eval.NTxResolutionContext;
import net.thevpc.ntexup.api.util.NTxNumberUtils;
import net.thevpc.ntexup.api.util.NTxUtils;
import net.thevpc.ntexup.extension.mwsimulator.NTxConductorOptions;
import net.thevpc.ntexup.extension.mwsimulator.NTxMwSimulationUtils;
import net.thevpc.ntexup.lib.geometry3d.NTxNumberElement3;
import net.thevpc.ntexup.lib.geometry3d.impl.NTx3DUtils;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NPairElement;
import net.thevpc.nuts.text.NMsg;
import net.thevpc.nuts.util.NOptional;

import java.util.Objects;

public class QucsParser {

    private static final String[] DISP_MODELS = {"Kirschning", "Kobayashi", "Yamashita", "Hammerstad", "Getsinger", "Schneider", "Pramanick"};
    private static final String[] MODELS = {"Hammerstad", "Wheeler", "Schneider"};

    /** qucsator's own spelling of one of the names, or a clear error */
    private static String qucsName(NElement v, String key, String[] names) {
        String s = v.asStringValue().orElse("");
        for (String n : names) {
            if (n.equalsIgnoreCase(s)) {
                return n;
            }
        }
        throw new IllegalArgumentException("Qucs: '" + key + "' expects one of " + String.join(", ", names) + ", not '" + s + "'");
    }

    private static double hertz(NElement v, String key) {
        double d = v.asNumber().flatMap(NTxNumberUtils::toHertz).orElse(0.0);
        if (!(d > 0)) {
            throw new IllegalArgumentException("Qucs: solve-band option '" + key + "' expects a positive frequency, as in " + key + ":6GHz");
        }
        return d;
    }

    public static QucsModelInfo parse(NTxFunctionCallContext args) {
        QucsModelInfo info = new QucsModelInfo();
        NTxResolutionContext context = args.scopedContext();

        for (NTxFunctionArg arg : args.args()) {
            NElement a = arg.eval();
            if (a.isNamedPair()) {
                NPairElement p = a.asNamedPair().get();
                String key = NTxUtils.uid(p.key().asStringValue().orElse(""));
                NElement pv = context.evalExpression(p.value()).orElse(p.value());
                switch (key) {
                    case "memory": {
                        info.memory = NTxDockerProvisioner.parseMemoryLimit("Qucs", pv.asStringValue().orElse(pv.toString()));
                        break;
                    }
                case "cpus": {
                    info.cpus = NTxDockerProvisioner.parseCpuLimit("Qucs", pv.asStringValue().orElse(pv.toString()));
                    break;
                }
                    case "freq":
                    case "frequency": {
                        NOptional<Double> d = pv.asNumber().flatMap(NTxNumberUtils::toHertz);
                        if (d.isPresent()) {
                            info.frequency = d.get();
                        }
                        break;
                    }
                    case "epsilonr":
                    case "permittivity": {
                        info.epsilonR = pv.asDoubleValue().orElse(4.4);
                        break;
                    }
                    case "losstangent":
                    case "loss-tangent":
                    case "tand":
                    case "tan-delta": {
                        info.lossTangent = pv.asDoubleValue().orElse(0.02);
                        break;
                    }
                    case "z0":
                    case "z":
                    case "zref": {
                        info.z0Ref = pv.asDoubleValue().orElse(50.0);
                        break;
                    }
                    case "dispmodel":
                    case "dispersion": {
                        info.dispModel = qucsName(pv, "dispersion", DISP_MODELS);
                        break;
                    }
                    case "model": {
                        info.model = qucsName(pv, "model", MODELS);
                        break;
                    }
                    case "conductor": {
                        info.conductor = NTxConductorOptions.parse("Qucs", pv, context, "rho", "thickness", "roughness");
                        break;
                    }
                    case "solve-points": {
                        int n = pv.asIntValue().orElse(-1);
                        if (n < 2) {
                            throw new IllegalArgumentException("Qucs: 'solve-points' expects an integer >= 2, as in solve-points:201");
                        }
                        info.solvePoints = n;
                        break;
                    }
                    case "solve-band": {
                        if (!pv.isAnyObject()) {
                            throw new IllegalArgumentException("Qucs: 'solve-band' expects an object, as in solve-band:{from:6GHz, to:9GHz}");
                        }
                        for (NElement c : pv.asObject().get().children()) {
                            if (!c.isNamedPair()) {
                                continue;
                            }
                            NPairElement bp = c.asNamedPair().get();
                            String bk = NTxUtils.uid(bp.key().asStringValue().orElse(""));
                            NElement bv = context.evalExpression(bp.value()).orElse(bp.value());
                            if ("from".equals(bk)) {
                                info.solveFrom = hertz(bv, bk);
                            } else if ("to".equals(bk)) {
                                info.solveTo = hertz(bv, bk);
                            } else {
                                throw new IllegalArgumentException("Qucs: unknown solve-band option '" + bk + "' (expected from or to)");
                            }
                        }
                        break;
                    }
                    case "dockerimage":
                    case "image": {
                        info.dockerImage = pv.asStringValue().orElse(QucsProvisioner.DEFAULT_DOCKER_IMAGE);
                        break;
                    }
                    case "geometry": {
                        info.geometryId = pv.asStringValue().orNull();
                        break;
                    }
                    case "simulationfallback":
                    case "simulation-fallback":
                    case "fallback": {
                        throw new IllegalArgumentException("Qucs: 'simulation-fallback' is no longer supported. "
                                + "A solver that produces no result now always fails instead of substituting "
                                + "an analytical approximation; remove the property.");
                    }
                }
            }
        }

        if (info.geometryId == null) {
            info.geometryId = NTxMwSimulationUtils.findSceneGeometryId(args);
        }

        if (info.geometryId != null) {
            String finalGeometryId = info.geometryId;
            NTxNode scene3D = context.findNodeByProperty("name",
                    e -> e.isAnyStringOrName() && e.asStringValue().get().equals(finalGeometryId)
            ).orNull();

            if (scene3D != null && Objects.equals(scene3D.type(), "scene3d")) {
                info.sceneNode = scene3D;
                info.resolutionContext = context;
                parseScene3D(scene3D, context, info);
            } else {
                context.log(NMsg.ofC("Qucs: 'geometry' %s could not be resolved in the current scope", finalGeometryId).asError());
            }
        }

        return info;
    }

    private static void parseScene3D(NTxNode scene3D, NTxResolutionContext context, QucsModelInfo info) {
        boolean hasExplicitAntenna = false;
        for (NTxNode child : scene3D.children()) {
            if (NTxMwSimulationUtils.isSimulationNode(child, "antenna")
                    || NTxMwSimulationUtils.isSimulationNode(child, "patch")
                    || NTxMwSimulationUtils.isSimulationNode(child, "feed")
                    || NTxMwSimulationUtils.isSimulationNode(child, "feedline")
                    || NTxMwSimulationUtils.isSimulationNode(child, "left-flank")
                    || NTxMwSimulationUtils.isSimulationNode(child, "right-flank")) {
                hasExplicitAntenna = true;
                break;
            }
        }

        for (NTxNode child : scene3D.children()) {
            String nodeType = child.type();
            String name = child.getName() == null ? "" : child.getName().trim();

            boolean isGround = NTxMwSimulationUtils.isSimulationNode(child, "ground");
            boolean isSubstrate = NTxMwSimulationUtils.isSimulationNode(child, "substrate");
            boolean isAntenna = NTxMwSimulationUtils.isSimulationNode(child, "antenna")
                    || NTxMwSimulationUtils.isSimulationNode(child, "patch")
                    || NTxMwSimulationUtils.isSimulationNode(child, "feed")
                    || NTxMwSimulationUtils.isSimulationNode(child, "feedline")
                    || NTxMwSimulationUtils.isSimulationNode(child, "left-flank")
                    || NTxMwSimulationUtils.isSimulationNode(child, "right-flank");
            boolean isSource = NTxMwSimulationUtils.isSimulationNode(child, "source");

            if ("box".equalsIgnoreCase(nodeType)) {
                NElement s = child.getPropertyValue("size").orNull();
                NElement p = child.getPropertyValue("position").orNull();
                if (s != null && p != null) {
                    NTxNumberElement3 ss = NTx3DUtils.resolveSize3DSI(context.evalExpression(s).orNull(), context);
                    NTxNumberElement3 pp = NTx3DUtils.resolveSize3DSI(context.evalExpression(p).orNull(), context);
                    if (ss != null && pp != null) {
                        double x1 = pp.x.asDoubleValue().orElse(0.0);
                        double y1 = pp.y.asDoubleValue().orElse(0.0);
                        double z1 = pp.z.asDoubleValue().orElse(0.0);
                        double xw = ss.x.asDoubleValue().orElse(0.0);
                        double yw = ss.y.asDoubleValue().orElse(0.0);
                        double zw = ss.z.asDoubleValue().orElse(0.0);
                        double x2 = x1 + xw;
                        double y2 = y1 + yw;
                        double z2 = z1 + zw;

                        QucsModelInfo.QucsBox box = new QucsModelInfo.QucsBox(x1, y1, z1, x2, y2, z2, name, nodeType);
                        box.isPatch = NTxMwSimulationUtils.isSimulationNode(child, "patch");
                        if (isGround) {
                            info.groundBoxes.add(box);
                            NTxMwSimulationUtils.warnIfFiniteGround(child, context, "Qucs", "the microstrip circuit model");
                        } else if (isSubstrate || (!isAntenna && !isSource && z2 <= 0 && zw > 0.0001)) {
                            info.substrateBoxes.add(box);
                        } else if (isSource) {
                            info.sourceBoxes.add(box);
                        } else if (isAntenna || (!hasExplicitAntenna && !isGround && !isSubstrate && z1 >= -1e-6)) {
                            info.antennaBoxes.add(box);
                        }
                    }
                }
            }
        }

        if (info.groundBoxes.isEmpty() && !info.substrateBoxes.isEmpty()) {
            QucsModelInfo.QucsBox sub = info.substrateBoxes.get(0);
            info.groundBoxes.add(new QucsModelInfo.QucsBox(sub.x1, sub.y1, sub.z1 - 0.035e-3, sub.x2, sub.y2, sub.z1, "ground", "ground"));
        }

        if (info.sourceBoxes.isEmpty() && !info.antennaBoxes.isEmpty()) {
            QucsModelInfo.QucsBox ant = info.antennaBoxes.get(0);
            double portYlen = Math.min(2e-3, (ant.y2 - ant.y1) * 0.1);
            if (portYlen <= 0) portYlen = 2e-3;
            info.sourceBoxes.add(new QucsModelInfo.QucsBox(ant.x1, ant.y1, ant.z1, ant.x2, ant.y1 + portYlen, ant.z2, "source", "source"));
        }
    }
}
