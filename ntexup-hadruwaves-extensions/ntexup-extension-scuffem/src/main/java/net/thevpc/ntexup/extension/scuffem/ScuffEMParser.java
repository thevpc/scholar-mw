package net.thevpc.ntexup.extension.scuffem;

import net.thevpc.ntexup.extension.mwsimulator.NTxDockerProvisioner;
import net.thevpc.ntexup.api.document.node.NTxNode;
import net.thevpc.ntexup.api.eval.NTxFunctionArg;
import net.thevpc.ntexup.api.eval.NTxFunctionCallContext;
import net.thevpc.ntexup.api.eval.NTxResolutionContext;
import net.thevpc.ntexup.api.util.NTxNumberUtils;
import net.thevpc.ntexup.api.util.NTxUtils;
import net.thevpc.ntexup.extension.mwsimulator.NTxMwSimulationUtils;
import net.thevpc.ntexup.lib.geometry3d.NTxNumberElement3;
import net.thevpc.ntexup.lib.geometry3d.impl.NTx3DUtils;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NPairElement;
import net.thevpc.nuts.text.NMsg;
import net.thevpc.nuts.util.NOptional;

import java.util.Objects;

public class ScuffEMParser {

    private static void parsePort(NElement port, NTxResolutionContext context, ScuffEMModelInfo info) {
        if (!port.isAnyObject()) {
            throw new IllegalArgumentException("SCUFF-EM: 'port' expects an object, as in port:{deembed:25mm}");
        }
        for (NElement c : port.asObject().get().children()) {
            if (!c.isNamedPair()) {
                continue;
            }
            NPairElement p = c.asNamedPair().get();
            String key = NTxUtils.uid(p.key().asStringValue().orElse(""));
            NElement v = context.evalExpression(p.value()).orElse(p.value());
            switch (key) {
                case "deembed":
                    info.portDeembed = portLengthMm(v, key, "25mm");
                    break;
                case "gap":
                    info.portGap = portLengthMm(v, key, "0.3mm");
                    break;
                case "stub":
                    info.portStub = portLengthMm(v, key, "3mm");
                    break;
                case "bin":
                    info.portBin = portLengthMm(v, key, "1mm");
                    break;
                case "stub-nodes": {
                    // fewer than 5 can put the gap edge where scuff's bound check aborts
                    int n = v.asIntValue().orElse(0);
                    if (n < 5) {
                        throw new IllegalArgumentException("SCUFF-EM: port option 'stub-nodes' expects an integer >= 5");
                    }
                    info.portStubNodes = n;
                    break;
                }
                case "window": {
                    double w = v.asDoubleValue().orElse(0.0);
                    if (!(w > 0 && w <= 1)) {
                        throw new IllegalArgumentException("SCUFF-EM: port option 'window' expects a fraction in (0, 1], as in window:0.8");
                    }
                    info.portWindow = w;
                    break;
                }
                default:
                    throw new IllegalArgumentException("SCUFF-EM: unknown port option '" + key
                            + "' (expected deembed, gap, stub, stub-nodes, window or bin)");
            }
        }
    }

    private static double portLengthMm(NElement v, String key, String example) {
        double metres = NTxNumberUtils.toMeter(v).orElse(0.0);
        if (metres <= 0) {
            throw new IllegalArgumentException("SCUFF-EM: port option '" + key + "' expects a positive length, as in " + example);
        }
        return metres * 1e3;
    }

    public static ScuffEMModelInfo parse(NTxFunctionCallContext args) {
        ScuffEMModelInfo info = new ScuffEMModelInfo();
        NTxResolutionContext context = args.scopedContext();

        for (NTxFunctionArg arg : args.args()) {
            NElement a = arg.eval();
            if (a.isNamedPair()) {
                NPairElement p = a.asNamedPair().get();
                String key = NTxUtils.uid(p.key().asStringValue().orElse(""));
                NElement pv = context.evalExpression(p.value()).orElse(p.value());
                switch (key) {
                    case "memory": {
                        info.memory = NTxDockerProvisioner.parseMemoryLimit("SCUFF-EM", pv.asStringValue().orElse(pv.toString()));
                        break;
                    }
                case "cpus": {
                    info.cpus = NTxDockerProvisioner.parseCpuLimit("SCUFF-EM", pv.asStringValue().orElse(pv.toString()));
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
                    case "mesh": {
                        if (!pv.isAnyObject()) {
                            throw new IllegalArgumentException("SCUFF-EM: 'mesh' expects an object, as in mesh:{resolution:1.5}");
                        }
                        for (NElement c : pv.asObject().get().children()) {
                            if (!c.isNamedPair()) {
                                continue;
                            }
                            NPairElement mp = c.asNamedPair().get();
                            String meshKey = NTxUtils.uid(mp.key().asStringValue().orElse(""));
                            NElement meshValue = context.evalExpression(mp.value()).orElse(mp.value());
                            if ("resolution".equals(meshKey)) {
                                info.meshResolution = meshValue.asDoubleValue().orElse(info.meshResolution);
                            } else if ("edge".equals(meshKey)) {
                                // triangle size along the conductor edges, in mm like resolution
                                info.meshEdge = meshValue.asDoubleValue().orElse(0.0);
                                if (!(info.meshEdge > 0)) {
                                    throw new IllegalArgumentException("SCUFF-EM: mesh option 'edge' expects a positive size in mm, as in mesh:{resolution:1.5, edge:0.6}");
                                }
                            } else if ("across".equals(meshKey)) {
                                // triangles across the narrowest strip; the extension's default is 2
                                info.meshAcross = meshValue.asDoubleValue().orElse(0.0);
                                if (!(info.meshAcross >= 1)) {
                                    throw new IllegalArgumentException("SCUFF-EM: mesh option 'across' expects a number >= 1, as in mesh:{across:1}");
                                }
                            } else if ("min".equals(meshKey)) {
                                // smallest triangle size along the outline, in mm; no floor by default
                                info.meshMin = meshValue.asDoubleValue().orElse(0.0);
                                if (!(info.meshMin > 0)) {
                                    throw new IllegalArgumentException("SCUFF-EM: mesh option 'min' expects a positive size in mm, as in mesh:{min:0.8}");
                                }
                            } else if ("edge-samples".equals(meshKey)) {
                                info.meshEdgeSamples = meshValue.asIntValue().orElse(0);
                                if (info.meshEdgeSamples < 2) {
                                    throw new IllegalArgumentException("SCUFF-EM: mesh option 'edge-samples' expects an integer >= 2, as in mesh:{edge-samples:800}");
                                }
                            } else if ("grade".equals(meshKey)) {
                                info.meshGrade = meshValue.asDoubleValue().orElse(0.0);
                                if (!(info.meshGrade > 0)) {
                                    throw new IllegalArgumentException("SCUFF-EM: mesh option 'grade' expects a positive number, as in mesh:{edge:0.6, grade:4}");
                                }
                            } else {
                                throw new IllegalArgumentException("SCUFF-EM: unknown mesh option '" + meshKey
                                        + "' (expected resolution, edge, across, min, edge-samples or grade)");
                            }
                        }
                        break;
                    }
                    case "port": {
                        parsePort(pv, context, info);
                        break;
                    }
                    case "meshresolution":
                    case "resolution": {
                        info.meshResolution = pv.asDoubleValue().orElse(2.5);
                        break;
                    }
                    case "solve-points": {
                        // solve-points:all solves every requested frequency
                        if (pv.isAnyStringOrName() && "all".equalsIgnoreCase(pv.asStringValue().orElse(""))) {
                            info.solvePoints = 0;
                        } else {
                            int n = pv.asIntValue().orElse(-1);
                            if (n < 2) {
                                throw new IllegalArgumentException("SCUFF-EM: 'solve-points' expects 'all' or an integer >= 2");
                            }
                            info.solvePoints = n;
                        }
                        break;
                    }
                    case "dockerimage":
                    case "image": {
                        info.dockerImage = pv.asStringValue().orElse(ScuffEMProvisioner.DEFAULT_DOCKER_IMAGE);
                        break;
                    }
                    case "mode": {
                        info.mode = pv.asStringValue().orElse("auto").toLowerCase();
                        break;
                    }
                    case "geometry": {
                        info.geometryId = pv.asStringValue().orNull();
                        break;
                    }
                    case "simulationfallback":
                    case "simulation-fallback":
                    case "fallback": {
                        throw new IllegalArgumentException("SCUFF-EM: 'simulation-fallback' is no longer supported. "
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
                context.log(NMsg.ofC("SCUFF-EM: 'geometry' %s could not be resolved in the current scope", finalGeometryId).asError());
            }
        }

        return info;
    }

    private static void parseScene3D(NTxNode scene3D, NTxResolutionContext context, ScuffEMModelInfo info) {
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

                        ScuffEMModelInfo.ScuffEMBox box = new ScuffEMModelInfo.ScuffEMBox(x1, y1, z1, x2, y2, z2, name, nodeType);
                        box.isPatch = NTxMwSimulationUtils.isSimulationNode(child, "patch");
                        if (isGround) {
                            info.groundBoxes.add(box);
                            NTxMwSimulationUtils.warnIfFiniteGround(child, context, "SCUFF-EM", "its layered-substrate (MOI) model");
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
            ScuffEMModelInfo.ScuffEMBox sub = info.substrateBoxes.get(0);
            info.groundBoxes.add(new ScuffEMModelInfo.ScuffEMBox(sub.x1, sub.y1, sub.z1 - 0.035e-3, sub.x2, sub.y2, sub.z1, "ground", "ground"));
        }

        if (info.sourceBoxes.isEmpty() && !info.antennaBoxes.isEmpty()) {
            ScuffEMModelInfo.ScuffEMBox ant = info.antennaBoxes.get(0);
            double portYlen = Math.min(2e-3, (ant.y2 - ant.y1) * 0.1);
            if (portYlen <= 0) portYlen = 2e-3;
            info.sourceBoxes.add(new ScuffEMModelInfo.ScuffEMBox(ant.x1, ant.y1, ant.z1, ant.x2, ant.y1 + portYlen, ant.z2, "source", "source"));
        }
    }
}
