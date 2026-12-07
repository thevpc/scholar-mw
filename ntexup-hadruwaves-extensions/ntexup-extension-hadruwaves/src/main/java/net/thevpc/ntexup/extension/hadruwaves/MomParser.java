package net.thevpc.ntexup.extension.hadruwaves;

import net.thevpc.ntexup.api.document.node.NTxNode;
import net.thevpc.ntexup.api.document.style.NTxProp;
import net.thevpc.ntexup.api.document.style.NTxPropName;
import net.thevpc.ntexup.api.eval.NTxFunctionArg;
import net.thevpc.ntexup.api.eval.NTxFunctionCallContext;
import net.thevpc.ntexup.api.eval.NTxResolutionContext;
import net.thevpc.ntexup.api.util.NTxNumberUtils;
import net.thevpc.ntexup.api.util.NTxUtils;
import net.thevpc.ntexup.extension.mwsimulator.NTxMwSimulationUtils;
import net.thevpc.ntexup.lib.geometry3d.NTxNumberElement3;
import net.thevpc.ntexup.lib.geometry3d.impl.NTx3DUtils;
import net.thevpc.nuts.elem.*;
import net.thevpc.nuts.log.NLog;
import net.thevpc.nuts.text.NMsg;
import net.thevpc.nuts.util.NOptional;
import net.thevpc.nuts.util.NStringUtils;
import net.thevpc.scholar.hadrumaths.Domain;
import net.thevpc.scholar.hadrumaths.Maths;
import net.thevpc.scholar.hadrumaths.geom.*;
import net.thevpc.scholar.hadrumaths.meshalgo.triconsdes.MeshTriangulationOptions;
import net.thevpc.scholar.hadruwaves.Boundary;
import net.thevpc.scholar.hadruwaves.Material;
import net.thevpc.scholar.hadruwaves.WallBorders;
import net.thevpc.scholar.hadruwaves.mom.*;
import net.thevpc.scholar.hadruwaves.mom.modes.BoxModeFunctions;
import net.thevpc.scholar.hadruwaves.mom.sources.Sources;
import net.thevpc.scholar.hadruwaves.mom.testfunctions.ListTestFunctions;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

public class MomParser {

    static List<HGeometry> findAntennaGeometry(NTxFunctionCallContext args) {
        String geometryId = null;
        NTxResolutionContext context = args.scopedContext();
        geometryId = NTxMwSimulationUtils.findSceneGeometryId(args);

        if (geometryId == null) {
            context.log(NMsg.ofC("missing 'geometry'").asError());
            return new ArrayList<>();
        }
        String finalGeometryId = geometryId;
        NTxNode scene3D = context.findNodeByProperty("name",
                e -> e.isAnyStringOrName() && e.asStringValue().get().equals(finalGeometryId)
        ).orNull();
        if (scene3D == null || !Objects.equals(scene3D.type(), "scene3d")) {
            context.log(NMsg.ofC("'geometry' %s could not be resolved in the current scope", finalGeometryId).asError());
            return new ArrayList<>();
        }
        NTxNumberElement3 sceneSize = NTxMwSimulationUtils.findSceneSize(scene3D, context).orDefault();
        NTxNumberElement3 scenePosition = NTxMwSimulationUtils.findScenePosition(scene3D, context).orDefault();
        return parsePlanarGeometriesByName(NElement.ofName("antenna"), args, scene3D, sceneSize, scenePosition);
    }

    static MomStructure createMomStructure(NTxFunctionCallContext args) {
        //h will populate from node later
        MomStructure str = new MomStructure();
        str.setLog(args.scopedContext().log());
        String geometryId = null;
        NTxResolutionContext context = args.scopedContext();
        geometryId = NTxMwSimulationUtils.findSceneGeometryId(args);

        if (geometryId == null) {
            context.log(NMsg.ofC("missing 'geometry'").asError());
            return null;
        }
        str.setName(geometryId);
        str.setProjectType(ProjectType.PLANAR_STRUCTURE);
        String finalGeometryId = geometryId;
        NTxNode scene3D = context.findNodeByProperty("name",
                e -> e.isAnyStringOrName() && e.asStringValue().get().equals(finalGeometryId)
        ).orNull();
        if (scene3D == null || !Objects.equals(scene3D.type(), "scene3d")) {
            context.log(NMsg.ofC("'geometry' %s could not be resolved in the current scope", finalGeometryId).asError());
            return null;
        }
        NTxNumberElement3 sceneSize = NTxMwSimulationUtils.findSceneSize(scene3D, context).orDefault();
        NTxNumberElement3 scenePosition = NTxMwSimulationUtils.findScenePosition(scene3D, context).orDefault();

        MoMSolverQueryInfo moMSolverQueryInfo = parseMoMSolverQuery(args, scene3D, sceneSize, scenePosition);
        str.setBorders(moMSolverQueryInfo.boundaries.lateral);
        str.setFrequency(moMSolverQueryInfo.frequency);
        str.setFirstBoxSpace(moMSolverQueryInfo.boundaries.bottom);
        str.setSecondBoxSpace(moMSolverQueryInfo.boundaries.top);
        str.setModeFunctions(moMSolverQueryInfo.modes);
        Domain domain = parseSubstrateDomain(args, scene3D);
        if (domain == null) {
            domain = Domain.ofBounds(-1, 1, -1, 1);
        }
        if (moMSolverQueryInfo.domainPadding != null) {
            domain = domain.pad(moMSolverQueryInfo.domainPadding.xwidth(), moMSolverQueryInfo.domainPadding.ywidth());
        }
        if (moMSolverQueryInfo.extension != null) {
            domain = moMSolverQueryInfo.extension.cover(domain);
        }
        str.setDomain(domain);
        str.setSources(moMSolverQueryInfo.sources);
        if (moMSolverQueryInfo.projectType != null) {
            str.setProjectType(moMSolverQueryInfo.projectType);
        } else if (moMSolverQueryInfo.sources instanceof net.thevpc.scholar.hadruwaves.mom.sources.PlanarSources) {
            str.setProjectType(ProjectType.PLANAR_STRUCTURE);
        }
        if (moMSolverQueryInfo.circuitType != null) {
            str.setCircuitType(moMSolverQueryInfo.circuitType);
        }
        if (moMSolverQueryInfo.solverType != null) {
            str.setSolverType(moMSolverQueryInfo.solverType);
        }
        boolean t = !isEmptyTestFunctions(moMSolverQueryInfo.testFunctions);
        boolean b = !isEmptyTestFunctions(moMSolverQueryInfo.basisFunctions);
        if (t && b) {
            context.log(NMsg.ofC("only galerkin is implemented for now. using basis functions and ignoring test functions").asError());
            str.setTestFunctions(moMSolverQueryInfo.basisFunctions);
        } else if (t) {
            str.setTestFunctions(moMSolverQueryInfo.testFunctions);
        } else if (b) {
            str.setTestFunctions(moMSolverQueryInfo.basisFunctions);
        } else {
            HGeometry geometry = parseDefaultGeometry(args, scene3D, sceneSize, scenePosition);
            if (geometry != null && moMSolverQueryInfo.extension != null) {
                geometry = moMSolverQueryInfo.extension.apply(geometry, false);
            }
            if (geometry != null) {
                str.setTestFunctions(TestFunctionsFactory.createRWG(geometry, new MeshTriangulationOptions().setMaxEdgeLength(
                        Maths.C/str.getFrequency()/10
                )));
            } else {
                context.log(NMsg.ofC("missing 'geometry'").asError());
            }
        }
        if (moMSolverQueryInfo.solverType == null && RWGDeltaGapBMatrix.hasRWG(str)) {
            str.setSolverType(MomSolverType.SPATIAL_MPIE);
        }
        if (moMSolverQueryInfo.charW != null) {
            str.getHintsManager().setHint("charW", moMSolverQueryInfo.charW);
        }
        if (moMSolverQueryInfo.epsEff != null) {
            str.getHintsManager().setHint("epsEff", moMSolverQueryInfo.epsEff);
        }
        if (moMSolverQueryInfo.green != null) {
            str.getHintsManager().setHint("mpieGreen", moMSolverQueryInfo.green);
            if ("layered".equals(moMSolverQueryInfo.green) && str.getSolverType() != MomSolverType.SPATIAL_MPIE) {
                context.log(NMsg.ofC("'green:layered' only applies to 'solver:mpie' (RWG); it is ignored by the %s solver", str.getSolverType()).asWarning());
            }
            if ("layered".equals(moMSolverQueryInfo.green) && (moMSolverQueryInfo.charW != null || moMSolverQueryInfo.epsEff != null)) {
                context.log(NMsg.ofC("'characteristic-width'/'effective-permittivity' are not used with 'green:layered'").asWarning());
            }
        }
        if (moMSolverQueryInfo.deembed != null) {
            str.getHintsManager().setHint("deembed", moMSolverQueryInfo.deembed);
        }
        if (moMSolverQueryInfo.extension != null) {
            // S11 is moved back from the gap of the longer line to the deck's own port plane
            str.getHintsManager().setHint("deembedShift", moMSolverQueryInfo.extension.length);
            if ("none".equals(moMSolverQueryInfo.deembed)) {
                context.log(NMsg.ofC("port extension with port-deembed:none: the raw delta-gap impedance is at the extended port, not the deck's port plane").asWarning());
            }
        }
        if (moMSolverQueryInfo.deembedSurfaceWave != null) {
            str.getHintsManager().setHint("deembedSurfaceWave", moMSolverQueryInfo.deembedSurfaceWave);
        }
        return str;
    }

    private static boolean isEmptyTestFunctions(TestFunctions testFunctions) {
        if (testFunctions == null) {
            return true;
        }
        if (testFunctions instanceof ListTestFunctions) {
            return ((ListTestFunctions) testFunctions).isEmpty();
        }
        return false;
    }

    private static MoMSolverQueryInfo parseMoMSolverQuery(NTxFunctionCallContext args, NTxNode scene3D, NTxNumberElement3 sceneSize, NTxNumberElement3 scenePosition) {
        MoMSolverQueryInfo query = new MoMSolverQueryInfo();
        NTxResolutionContext context = args.scopedContext();
        // the port extension changes the geometry that basis-functions and sources resolve, so it is
        // read before them whatever the argument order
        for (NTxFunctionArg arg : args.args()) {
            NElement a = arg.eval();
            if (a.isNamedPair() && "port".equals(NTxUtils.uid(a.asNamedPair().get().key().asStringValue().orElse("")))) {
                parsePort(args.scopedContext().evalExpression(a.asNamedPair().get().value()).get(), context, query);
            }
        }
        if (query.portExtension > 0) {
            query.extension = PortExtension.of(args, scene3D, sceneSize, scenePosition, query.portExtension);
        }
        for (NTxFunctionArg arg : args.args()) {
            NElement a = arg.eval();
            if (a.isNamedPair()) {
                NPairElement p = a.asNamedPair().get();
                NElement pv = args.scopedContext().evalExpression(p.value()).get();
                switch (NTxUtils.uid(p.key().asStringValue().orElse(""))) {
                    case "port": {
                        break; // read above
                    }
                    case "geometry": {
                        query.geometry = context.evalExpression(pv).flatMap(NElement::asStringValue).orNull();
                        break;
                    }
                    case "frequency": {
                        NNumberElement ne = context.evalExpression(pv).flatMap(NElement::asNumber).orNull();
                        if (ne != null) {
                            query.frequency = NTxNumberUtils.toHertz(ne).get();
                        }
                        break;
                    }
                    case "modes": {
                        query.modes = BoxModeFunctions.parse(pv, e -> context.evalExpression(e).orElse(e)).orDefault();
                        break;
                    }
                    case "boundaries": {
                        query.boundaries = parseMoMSolverQueryBoundaries(pv, args, scene3D);
                        break;
                    }
                    case "domain-padding": {
                        query.domainPadding = parseDomainPadding(pv, args, scene3D).orNull();
                        break;
                    }
                    case "test-functions":
                    case "test": {
                        query.testFunctions = parseTestFunctions(pv, args, scene3D, sceneSize, scenePosition, query.extension);
                        break;
                    }
                    case "basis-functions":
                    case "basis": {
                        query.basisFunctions = parseTestFunctions(pv, args, scene3D, sceneSize, scenePosition, query.extension);
                        break;
                    }
                    case "sources": {
                        NOptional<Sources> s = SourceFactory.parseSources(pv, geometryResolver(args, scene3D, sceneSize, scenePosition, query.extension));
                        if (!s.isPresent()) {
                            context.log(NMsg.ofC("missing 'sources'").asError());
                        } else {
                            query.sources = s.get();
                        }
                        break;
                    }
                    case "project-type":
                    case "structure-type":
                    case "type": {
                        String s = pv.asStringValue().orElse("").toUpperCase();
                        if (s.contains("PLANAR")) {
                            query.projectType = ProjectType.PLANAR_STRUCTURE;
                        } else if (s.contains("WAVE") || s.contains("GUIDE")) {
                            query.projectType = ProjectType.WAVE_GUIDE;
                        }
                        break;
                    }
                    case "circuit-type": {
                        String s = pv.asStringValue().orElse("").toUpperCase();
                        if (s.contains("PARALLEL")) {
                            query.circuitType = CircuitType.PARALLEL;
                        } else if (s.contains("SERIAL")) {
                            query.circuitType = CircuitType.SERIAL;
                        }
                        break;
                    }
                    case "solver-type":
                    case "solver": {
                        String s = pv.asStringValue().orElse("").toUpperCase();
                        if (s.contains("MPIE") || s.contains("SPATIAL")) {
                            query.solverType = MomSolverType.SPATIAL_MPIE;
                        } else if (s.contains("MODAL") || s.contains("CAVITY")) {
                            query.solverType = MomSolverType.CAVITY_MODAL;
                        }
                        break;
                    }
                    case "characteristic-width":
                    case "char-width":
                    case "charw": {
                        NNumberElement ne = context.evalExpression(pv).flatMap(NElement::asNumber).orNull();
                        if (ne != null) {
                            query.charW = NTxNumberUtils.toMeter(ne).orNull();
                        }
                        break;
                    }
                    case "green":
                    case "green-function":
                    case "kernel": {
                        // MPIE kernel: "layered" = grounded-slab Sommerfeld Green's function (open substrate,
                        // no box); "homogeneous" = legacy epsEff + image kernel (default)
                        String s = context.evalExpression(pv).flatMap(NElement::asStringValue).orElse("").trim().toLowerCase();
                        if (s.equals("layered") || s.equals("sommerfeld") || s.equals("open")) {
                            query.green = "layered";
                        } else if (s.equals("homogeneous") || s.equals("legacy")) {
                            query.green = "homogeneous";
                        } else {
                            context.log(NMsg.ofC("invalid 'green' %s, expected layered|homogeneous", s).asError());
                        }
                        break;
                    }
                    case "port-deembed":
                    case "deembed": {
                        // RWG port de-embedding: "lsq" (wave fit, beta from the solution), "legacy" (two
                        // planes, closed-form beta), "none" (raw delta-gap impedance). Default: lsq with
                        // the layered kernel, legacy otherwise.
                        String s = context.evalExpression(pv).flatMap(NElement::asStringValue).orElse("").trim().toLowerCase();
                        if (s.equals("lsq") || s.equals("legacy") || s.equals("none")) {
                            query.deembed = s;
                        } else {
                            context.log(NMsg.ofC("invalid 'port-deembed' %s, expected lsq|legacy|none", s).asError());
                        }
                        break;
                    }
                    case "port-surface-wave": {
                        // LSQ port: also fit the TM0 surface wave riding on the port line. auto (default with
                        // green:layered): kept when it at least halves the fit residual
                        String s = context.evalExpression(pv).flatMap(NElement::asStringValue).orElse("").trim().toLowerCase();
                        if (s.equals("true") || s.equals("false") || s.equals("auto")) {
                            query.deembedSurfaceWave = s;
                        } else {
                            context.log(NMsg.ofC("invalid 'port-surface-wave' %s, expected auto|true|false", s).asError());
                        }
                        break;
                    }
                    case "effective-permittivity":
                    case "eps-eff":
                    case "epseff": {
                        query.epsEff = pv.asNumberValue().map(Number::doubleValue).orNull();
                        break;
                    }
                }
            }
        }
        if (query.modes == null) {
            query.modes = new BoxModeFunctions().setSize(1024);
        }
        if (query.sources == null) {
            context.log(NMsg.ofC("missing 'sources'").asError());
        }
        if (query.basisFunctions == null && query.testFunctions == null) {
            context.log(NMsg.ofC("missing 'basisFunctions' and/or 'testFunctions'").asError());
        }
        return query;
    }

    private static TestFunctions parseTestFunctions(NElement value, NTxFunctionCallContext args, NTxNode scene3D, NTxNumberElement3 sceneSize, NTxNumberElement3 scenePosition, PortExtension ext) {
        Function<NElement, NElement> evaluator = x -> args.scopedContext().evalExpression(x).orElse(x);
        return TestFunctionsFactory.parseTestFunctions(value, evaluator, geometryResolver(args, scene3D, sceneSize, scenePosition, ext)).orDefault();
    }

    private static Function<NElement, HGeometry> geometryResolver(NTxFunctionCallContext args, NTxNode scene3D, NTxNumberElement3 sceneSize, NTxNumberElement3 scenePosition, PortExtension ext) {
        return new Function<NElement, HGeometry>() {
            @Override
            public HGeometry apply(NElement element) {
                if (element == null) {
                    HGeometry g = parseDefaultGeometry(args, scene3D, sceneSize, scenePosition);
                    return ext == null ? g : ext.apply(g, false);
                }
                HGeometry g = parsePlanarGeometryByName(element, args, scene3D, sceneSize, scenePosition);
                if (ext == null || g == null) {
                    return g;
                }
                return ext.apply(g, isSourceName(element, args, scene3D));
            }
        };
    }

    /** true when every scene node of that name is a source node. */
    private static boolean isSourceName(NElement element, NTxFunctionCallContext args, NTxNode scene3D) {
        String v = args.scopedContext().evalExpression(element).flatMap(NElement::asStringValue).orElse("");
        boolean any = false;
        for (NTxNode child : scene3D.children()) {
            if (NTxMwSimulationUtils.isSimulationNode(child, v)) {
                if (!NTxMwSimulationUtils.isSimulationNode(child, "source")) {
                    return false;
                }
                any = true;
            }
        }
        return any;
    }

    /**
     * port:{deembed:30mm} (the length option shared with the SCUFF-EM and OpenEMS bridges; extension: is a
     * synonym) and port:{deembed:lsq|legacy|none} (the method, as the top-level port-deembed).
     */
    private static void parsePort(NElement port, NTxResolutionContext context, MoMSolverQueryInfo query) {
        if (!port.isAnyObject()) {
            context.log(NMsg.ofC("'port' expects an object, as in port:{deembed:30mm}").asError());
            return;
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
                case "extension": {
                    NOptional<Double> len = v.isAnyString() ? NOptional.ofNamedEmpty("length") : NTxNumberUtils.toMeter(v);
                    if (len.isPresent()) {
                        double m = len.get();
                        if (!(m >= 0) || !Double.isFinite(m)) {
                            context.log(NMsg.ofC("invalid port %s %s, expected a length such as 30mm", key, v).asError());
                        } else {
                            query.portExtension = m;
                        }
                    } else {
                        String s = v.asStringValue().orElse("").trim().toLowerCase();
                        if (key.equals("deembed") && (s.equals("lsq") || s.equals("legacy") || s.equals("none"))) {
                            query.deembed = s;
                        } else {
                            context.log(NMsg.ofC("invalid port %s %s, expected a length such as 30mm%s", key, v,
                                    key.equals("deembed") ? " or lsq|legacy|none" : "").asError());
                        }
                    }
                    break;
                }
                default:
                    context.log(NMsg.ofC("unknown port option '%s' (expected deembed or extension)", key).asWarning());
            }
        }
    }

    private static HGeometry parsePlanarGeometry(NTxNode node, NTxFunctionCallContext args, NTxNode scene3D, NTxNumberElement3 sceneSize, NTxNumberElement3 scenePosition) {
        String t = node.type();
        NTxResolutionContext context = args.scopedContext();

        switch (NTxUtils.uid(t == null ? "" : t.trim())) {
            case "box": {
                NElement s = node.getPropertyValue("size").orNull();
                NElement p = node.getPropertyValue("position").orNull();
                if (s != null && p != null) {
                    p = context.evalExpression(p).orNull();
                    NTxNumberElement3 ss = NTx3DUtils.resolveSize3DSI(context.evalExpression(s).orNull(), context);
                    NTxNumberElement3 pp = NTx3DUtils.resolveSize3DSI(context.evalExpression(p).orNull(), context);
                    List<HPoint> realPoints = new ArrayList<>();
                    if (ss != null && pp != null) {
                        double zs = ss.z.asDoubleValue().orElse(0.0);
                        double zp = pp.z.asDoubleValue().orElse(0.0);
                        double xmin = pp.x.asDoubleValue().orElse(0.0);
                        double ymin = pp.y.asDoubleValue().orElse(0.0);
                        double xw = ss.x.asDoubleValue().orElse(0.0);
                        double yw = ss.y.asDoubleValue().orElse(0.0);
                        double xmax = xmin + xw;
                        double ymax = ymin + yw;
                        realPoints.add(new HPoint(xmin, ymin));
                        realPoints.add(new HPoint(xmax, ymin));
                        realPoints.add(new HPoint(xmax, ymax));
                        realPoints.add(new HPoint(xmin, ymax));
                        return new DefaultHPolygon(realPoints);
                    }
                }
                break;
            }
            case "polygon": {
                NOptional<NTxProp> points = node.getProperty(NTxPropName.POINTS);
                if (points.isPresent()) {
                    NOptional<NElement> pointsEv = context.evalExpression(points.get().getValue());
                    if (pointsEv.isPresent()) {
                        NElement pointsValue = pointsEv.get();
                        if (pointsValue.isArray()) {
                            NArrayElement arr = pointsValue.asArray().get();
                            List<HPoint> realPoints = new ArrayList<>();
                            for (NElement child : arr.children()) {
                                NTxNumberElement3 e = NTx3DUtils.resolveSize3D(child, context);
                                if (e == null) {
                                    return null;
                                }
                                realPoints.add(
                                        new HPoint(
                                                NTxNumberUtils.evalMeterPosition(e.x, sceneSize.x, scenePosition.x),
                                                NTxNumberUtils.evalMeterPosition(e.y, sceneSize.y, scenePosition.y)
                                        )
                                );
                            }
                            return new DefaultHPolygon(realPoints);
                        }
                    }
                }
            }
        }
        return null;
    }

    private static BoxSpace findBottomSpaceFromScene(NTxNode scene3D, NTxFunctionCallContext args) {
        NTxResolutionContext context = args.scopedContext();
        for (NTxNode child : scene3D.children()) {
            if (NTxMwSimulationUtils.isSimulationNode(child, "ground")) {
                NElement s = child.getPropertyValue("size").orNull();
                NElement p = child.getPropertyValue("position").orNull();
                if (s != null && p != null) {
                    p = context.evalExpression(p).orNull();
                    NTxNumberElement3 ss = NTx3DUtils.resolveSize3DSI(context.evalExpression(s).orNull(), context);
                    NTxNumberElement3 pp = NTx3DUtils.resolveSize3DSI(context.evalExpression(p).orNull(), context);
                    if (ss != null && pp != null) {
                        double zs = ss.z.asDoubleValue().orElse(0.0);
                        double zp = pp.z.asDoubleValue().orElse(0.0);
                        double p2 = zs + zp;
                        if (p2 <= 0) {
                            return BoxSpace.shortCircuit(Material.PEC, Math.abs(p2));
                        }
                    }
                }
            }
        }
        return null;
    }

    private static HGeometry parseDefaultGeometry(NTxFunctionCallContext args, NTxNode scene3D, NTxNumberElement3 sceneSize, NTxNumberElement3 scenePosition) {
        List<HGeometry> allGeometries = new ArrayList<>();
        for (NTxNode child : scene3D.children()) {
            if (NTxMwSimulationUtils.isSimulationNode(child, "antenna")) {
                HGeometry geometry = parsePlanarGeometry(child, args, scene3D, sceneSize, scenePosition);
                if (geometry == null) {
                    args.log(NMsg.ofC("unable to resolve %s as default antenna geometry", child).asError());
                } else {
                    allGeometries.add(geometry);
                }
            }
        }
        if (allGeometries.isEmpty()) {
            return null;
        }
        if (allGeometries.size() == 1) {
            return allGeometries.get(0);
        }
        HGeometry geometry = allGeometries.get(0);
        for (int i = 1; i < allGeometries.size(); i++) {
            geometry = geometry.addGeometry(allGeometries.get(i));
        }
        return geometry;
    }

    private static Domain parseSubstrateDomain(NTxFunctionCallContext args, NTxNode scene3D) {
        NTxResolutionContext context = args.scopedContext();
        for (NTxNode child : scene3D.children()) {
            if (NTxMwSimulationUtils.isSimulationNode(child, "substrate")) {
                if (child.type().equalsIgnoreCase("box")) {
                    NElement s = child.getPropertyValue("size").orNull();
                    NElement p = child.getPropertyValue("position").orNull();
                    if (s != null && p != null) {
                        p = context.evalExpression(p).orNull();
                        NTxNumberElement3 ss = NTx3DUtils.resolveSize3DSI(context.evalExpression(s).orNull(), context);
                        NTxNumberElement3 pp = NTx3DUtils.resolveSize3DSI(context.evalExpression(p).orNull(), context);
                        if (ss != null && pp != null) {
                            return Domain.ofWidth(
                                    pp.x.asDoubleValue().get(),
                                    ss.x.asDoubleValue().get(),
                                    pp.y.asDoubleValue().get(),
                                    ss.y.asDoubleValue().get()
                            );
                        }
                    }
                }
            }
        }
        return null;
    }

    private static HGeometry parsePlanarGeometryByName(NElement value, NTxFunctionCallContext args, NTxNode scene3D, NTxNumberElement3 sceneSize, NTxNumberElement3 scenePosition) {
        NOptional<NElement> evaluated = args.scopedContext().evalExpression(value);
        if (!evaluated.isPresent()) {
            return null;
        }
        NOptional<String> v = evaluated.flatMap(NElement::asStringValue);
        if (!v.isPresent()) {
            args.log(NMsg.ofC("invalid geometry name :  %s", value).asError());
            return null;
        }
        List<HGeometry> all = new ArrayList<>();
        for (NTxNode child : scene3D.children()) {
            if (NTxMwSimulationUtils.isSimulationNode(child, v.get())) {
                HGeometry g = parsePlanarGeometry(child, args, scene3D, sceneSize, scenePosition);
                if (g == null) {
                    args.log(NMsg.ofC("unable to parse geometry named :  %s from %s", v.get(), child).asError());
                }
                all.add(g);
            }
        }
        if (all.isEmpty()) {
            args.log(NMsg.ofC("not found geometry named :  %s", v.get()).asError());
        }
        if (all.size() == 1) {
            return all.get(0);
        }
        HGeometryList gl=new DefaultHGeometryList();
        for (int i = 0; i < all.size(); i++) {
            gl.add(all.get(i));
        }
        return gl;
    }

    private static List<HGeometry> parsePlanarGeometriesByName(NElement value, NTxFunctionCallContext args, NTxNode scene3D, NTxNumberElement3 sceneSize, NTxNumberElement3 scenePosition) {
        NOptional<NElement> evaluated = args.scopedContext().evalExpression(value);
        if (!evaluated.isPresent()) {
            return null;
        }
        NOptional<String> v = evaluated.flatMap(NElement::asStringValue);
        if (!v.isPresent()) {
            args.log(NMsg.ofC("invalid geometry name :  %s", value).asError());
            return null;
        }
        List<HGeometry> all = new ArrayList<>();
        for (NTxNode child : scene3D.children()) {
            if (NTxMwSimulationUtils.isSimulationNode(child, v.get())) {
                HGeometry g = parsePlanarGeometry(child, args, scene3D, sceneSize, scenePosition);
                if (g == null) {
                    args.log(NMsg.ofC("unable to parse geometry named :  %s from %s", v.get(), child).asError());
                }
                all.add(g);
            }
        }
        return all;
    }

    private static NOptional<Domain> parseDomainPadding(NElement value, NTxFunctionCallContext args, NTxNode scene3D) {
        if (value == null || value.isNull()) {
            return NOptional.ofNamedEmpty("domain");
        }
        if (NTxMwSimulationUtils.isTuple(value)) {
            java.util.List<NElement> g = NTxMwSimulationUtils.getTupleChildren(value);
            if (g.size() == 2) {
                NOptional<Double> a = NTxNumberUtils.toMeter(_compiler(args.scopedContext()).apply(g.get(0)));
                NOptional<Double> b = NTxNumberUtils.toMeter(_compiler(args.scopedContext()).apply(g.get(1)));
                if (a.isPresent() && b.isPresent()) {
                    double aa = a.get();
                    double bb = b.get();
                    if (aa >= 0 && bb >= 0 && Double.isFinite(aa) && Double.isFinite(bb)) {
                        return NOptional.of(Domain.ofWidth(0, aa, 0, bb));
                    }
                }
            }
        }
        NLog.ofScoped(Material.class).log(NMsg.ofC("invalid domain %s", value).asError());
        return NOptional.ofNamedError(NMsg.ofC("domain %s", value).asError());
    }

    private static MoMSolverQueryBoundaries parseMoMSolverQueryBoundaries(NElement value, NTxFunctionCallContext args, NTxNode scene3D) {
        NTxResolutionContext context = args.scopedContext();
        NOptional<NElement> b = context.evalExpression(value);
        MoMSolverQueryBoundaries bb = new MoMSolverQueryBoundaries();
        if (b.isPresent()) {
            if (b.get().isObject()) {
                for (NElement child : b.get().asObject().get().children()) {
                    if (child.isNamedPair()) {
                        NPairElement p = child.asPair().get();
                        switch (NTxUtils.uid(p.key().asStringValue().orElse(""))) {
                            case "bottom": {
                                bb.bottom = BoxSpace.parse(p.value(),
                                        _compiler(context)
                                ).ifEmptyUse(() -> NOptional.of(BoxSpace.shortCircuit(Material.PEC, 0))).orDefault();
                                BoxSpace bs = findBottomSpaceFromScene(scene3D, args);
                                if (bs != null) {
                                    bb.bottom = new BoxSpace(
                                            bb.bottom.getLimit(),
                                            bb.bottom.getMaterial(),
                                            bs.getWidth()
                                    );
                                }
                                break;
                            }
                            case "top": {
                                bb.top = BoxSpace.parse(p.value(), _compiler(context)).ifEmptyUse(() -> NOptional.of(BoxSpace.matchedLoad())).orDefault();
                                break;
                            }
                            case "lateral": {
                                bb.lateral = WallBorders.of(p.value().asStringValue().orElse(""));
                                break;
                            }
                            case "front":
                            case "south": {
                                Boundary boundary = parseBoundary(p.value(), args);
                                if (bb.lateral == null) {
                                    bb.lateral = WallBorders.of(boundary, boundary, boundary, boundary);
                                } else {
                                    bb.lateral = WallBorders.of(bb.lateral.north, bb.lateral.west, boundary, bb.lateral.west);
                                }
                                break;
                            }
                            case "back":
                            case "north": {
                                Boundary boundary = parseBoundary(p.value(), args);
                                if (bb.lateral == null) {
                                    bb.lateral = WallBorders.of(boundary, boundary, boundary, boundary);
                                } else {
                                    bb.lateral = WallBorders.of(boundary, bb.lateral.east, bb.lateral.south, bb.lateral.west);
                                }
                                break;
                            }
                            case "left":
                            case "west": {
                                Boundary boundary = parseBoundary(p.value(), args);
                                if (bb.lateral == null) {
                                    bb.lateral = WallBorders.of(boundary, boundary, boundary, boundary);
                                } else {
                                    bb.lateral = WallBorders.of(bb.lateral.north, bb.lateral.east, bb.lateral.south, boundary);
                                }
                                break;
                            }
                            case "right":
                            case "east": {
                                Boundary boundary = parseBoundary(p.value(), args);
                                if (bb.lateral == null) {
                                    bb.lateral = WallBorders.of(boundary, boundary, boundary, boundary);
                                } else {
                                    bb.lateral = WallBorders.of(bb.lateral.north, boundary, bb.lateral.south, bb.lateral.west);
                                }
                                break;
                            }
                        }
                    }
                }
            } else {
                context.log(NMsg.ofC("'boundaries' should be an object. found %s", b).asError());
            }
        }
        if (bb.bottom == null) {
            bb.bottom = BoxSpace.shortCircuit(Material.PEC, 1E-10);
        }
        if (bb.top == null) {
            bb.top = BoxSpace.matchedLoad();
        }

        if (bb.lateral == null) {
            bb.lateral = WallBorders.EEEE;
        }

        return bb;
    }

    private static Function<NElement, NElement> _compiler(NTxResolutionContext context) {
        return a -> context.evalExpression(a).orNull();
    }

    private static Boundary parseBoundary(NElement value, NTxFunctionCallContext args) {
        return Boundary.parse(value.asStringValue().get()).ifNonPresent(
                () -> args.log(NMsg.ofC("invalid 'boundary'  %s", value).asError())
        ).orElse(Boundary.NOTHING);
    }

    private static class MoMSolverQueryBoundaries {

        WallBorders lateral;
        BoxSpace top;
        BoxSpace bottom;
    }

    private static class MoMSolverQueryInfo {

        double frequency;
        String geometry;
        ModeFunctions modes;
        MoMSolverQueryBoundaries boundaries;
        TestFunctions testFunctions;
        TestFunctions basisFunctions;
        Sources sources;
        Domain domainPadding;
        ProjectType projectType;
        CircuitType circuitType;
        MomSolverType solverType;
        Double charW;
        Double epsEff;
        String green;
        String deembed;
        String deembedSurfaceWave;
        double portExtension;
        PortExtension extension;
    }

    /**
     * Port extension: the feed line is drawn {@code length} longer beyond the source, the source moves to
     * the new end, and the de-embedder refers S11 back to the original source plane (hint deembedShift).
     * The substrate and ground are infinite in the layered MoM, so the extra line only gives the port wave
     * fit enough uniform line; the physical structure and the reference plane are unchanged.
     */
    static final class PortExtension {
        final double length;
        final Domain source;
        final Domain line;    // the added strip
        final double dx, dy;  // the source's move

        private PortExtension(double length, Domain source, Domain line, double dx, double dy) {
            this.length = length;
            this.source = source;
            this.line = line;
            this.dx = dx;
            this.dy = dy;
        }

        static PortExtension of(NTxFunctionCallContext args, NTxNode scene3D, NTxNumberElement3 sceneSize, NTxNumberElement3 scenePosition, double length) {
            List<HGeometry> srcs = new ArrayList<>();
            List<HGeometry> ants = new ArrayList<>();
            for (NTxNode child : scene3D.children()) {
                boolean isSrc = NTxMwSimulationUtils.isSimulationNode(child, "source");
                boolean isAnt = NTxMwSimulationUtils.isSimulationNode(child, "antenna");
                if (isSrc || isAnt) {
                    HGeometry g = parsePlanarGeometry(child, args, scene3D, sceneSize, scenePosition);
                    if (g != null) {
                        (isSrc ? srcs : ants).add(g);
                    }
                }
            }
            if (srcs.size() != 1 || ants.isEmpty()) {
                args.log(NMsg.ofC("port extension needs exactly one source and an antenna geometry (found %s sources); ignored", srcs.size()).asError());
                return null;
            }
            return of(srcs.get(0).getDomain(), ants, length, args);
        }

        /** The open side of the source box: no metal just beyond it, metal just beyond the opposite side. */
        static PortExtension of(Domain s, List<HGeometry> antenna, double length, NTxFunctionCallContext logTo) {
            double cx = (s.xmin() + s.xmax()) / 2, cy = (s.ymin() + s.ymax()) / 2;
            double e = 1e-3 * Math.min(s.xwidth(), s.ywidth());
            double[][] sides = {
                    {cx, s.ymin() - e, cx, s.ymax() + e, 0, -1},
                    {cx, s.ymax() + e, cx, s.ymin() - e, 0, 1},
                    {s.xmin() - e, cy, s.xmax() + e, cy, -1, 0},
                    {s.xmax() + e, cy, s.xmin() - e, cy, 1, 0}};
            PortExtension found = null;
            int n = 0;
            for (double[] d : sides) {
                if (!contains(antenna, d[0], d[1]) && contains(antenna, d[2], d[3])) {
                    double ux = d[4], uy = d[5];
                    Domain line = uy < 0 ? Domain.ofBounds(s.xmin(), s.xmax(), s.ymin() - length, s.ymin())
                            : uy > 0 ? Domain.ofBounds(s.xmin(), s.xmax(), s.ymax(), s.ymax() + length)
                            : ux < 0 ? Domain.ofBounds(s.xmin() - length, s.xmin(), s.ymin(), s.ymax())
                            : Domain.ofBounds(s.xmax(), s.xmax() + length, s.ymin(), s.ymax());
                    found = new PortExtension(length, s, line, ux * length, uy * length);
                    n++;
                }
            }
            if (n != 1) {
                if (logTo != null) {
                    logTo.log(NMsg.ofC("port extension: the source box %s is not at the open end of a line (%s candidate sides); ignored", s, n).asError());
                }
                return null;
            }
            return found;
        }

        private static boolean contains(List<HGeometry> gs, double x, double y) {
            for (HGeometry g : gs) {
                if (g.contains(x, y)) {
                    return true;
                }
            }
            return false;
        }

        /** the source moved out to the end of the extension, or the conductor with the extension added */
        HGeometry apply(HGeometry g, boolean isSource) {
            if (isSource) {
                Domain d = g.getDomain();
                return box(d.xmin() + dx, d.xmax() + dx, d.ymin() + dy, d.ymax() + dy);
            }
            double cx = (source.xmin() + source.xmax()) / 2, cy = (source.ymin() + source.ymax()) / 2;
            if (!g.contains(cx, cy)) {
                return g; // a conductor that does not carry the port
            }
            return g.addGeometry(box(line.xmin(), line.xmax(), line.ymin(), line.ymax()));
        }

        Domain cover(Domain d) {
            return Domain.ofBounds(Math.min(d.xmin(), line.xmin()), Math.max(d.xmax(), line.xmax()),
                    Math.min(d.ymin(), line.ymin()), Math.max(d.ymax(), line.ymax()));
        }

        private static HGeometry box(double x0, double x1, double y0, double y1) {
            List<HPoint> pts = new ArrayList<>();
            pts.add(new HPoint(x0, y0));
            pts.add(new HPoint(x1, y0));
            pts.add(new HPoint(x1, y1));
            pts.add(new HPoint(x0, y1));
            return new DefaultHPolygon(pts);
        }
    }
}
