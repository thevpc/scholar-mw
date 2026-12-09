package net.thevpc.ntexup.extension.mwsimulator;

import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.document.node.NTxNode;
import net.thevpc.ntexup.api.document.style.NTxProp;
import net.thevpc.ntexup.api.eval.NTxFunctionArg;
import net.thevpc.ntexup.api.eval.NTxFunctionCallContext;
import net.thevpc.ntexup.api.eval.NTxResolutionContext;
import net.thevpc.ntexup.api.eval.NTxFutureObj;
import net.thevpc.ntexup.api.eval.NTxObj;
import net.thevpc.ntexup.api.eval.NTxObjs;
import net.thevpc.ntexup.api.eval.NTxValueByType;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.api.util.NTxUtils;
import net.thevpc.ntexup.lib.geometry3d.NTxNumberElement3;
import net.thevpc.ntexup.lib.geometry3d.impl.NTx3DUtils;
import net.thevpc.nuts.elem.*;
import net.thevpc.nuts.text.NMsg;
import net.thevpc.nuts.util.NBlankable;
import net.thevpc.nuts.util.NNameFormat;
import net.thevpc.nuts.util.NOptional;
import net.thevpc.nuts.util.NStringUtils;

import java.util.*;


public class NTxMwSimulationUtils {

    /**
     * When enabled, a solver failure aborts the run instead of being rendered
     * as an error node while the process still reports success. This makes a
     * failed simulation observable to CI and to the {@code ntexup} exit code.
     * <p>
     * Enabled by system property {@code ntexup.simulation.fail-on-error=true}
     * or environment variable {@code NTEXUP_SIMULATION_FAIL_ON_ERROR=true}.
     */
    public static final String FAIL_ON_ERROR_PROPERTY = "ntexup.simulation.fail-on-error";
    public static final String FAIL_ON_ERROR_ENV = "NTEXUP_SIMULATION_FAIL_ON_ERROR";

    public static boolean isFailOnSimulationError() {
        String v = System.getProperty(FAIL_ON_ERROR_PROPERTY);
        if (v == null) {
            v = System.getenv(FAIL_ON_ERROR_ENV);
        }
        if (v == null) {
            return false;
        }
        v = v.trim();
        return v.isEmpty() || "true".equalsIgnoreCase(v) || "yes".equalsIgnoreCase(v) || "1".equals(v);
    }

    /**
     * When enabled, every plan is compiled and hashed as usual but no solver
     * runs: each plan resolves to an empty result set with the status
     * "dry-run". Used to measure which plans a document edit invalidates
     * without paying for the solves.
     * <p>
     * Enabled by system property {@code ntexup.simulation.dry-run=true}
     * or environment variable {@code NTEXUP_SIMULATION_DRY_RUN=true}.
     */
    public static final String DRY_RUN_PROPERTY = "ntexup.simulation.dry-run";
    public static final String DRY_RUN_ENV = "NTEXUP_SIMULATION_DRY_RUN";

    /**
     * When set to a file path, one tab-separated line per submitted plan is
     * appended to it: plan name, plan class, plan hash. The plan id is random
     * per render, so the name is the stable key across runs.
     * <p>
     * Set by system property {@code ntexup.simulation.hash-log=<path>}
     * or environment variable {@code NTEXUP_SIMULATION_HASH_LOG=<path>}.
     */
    public static final String HASH_LOG_PROPERTY = "ntexup.simulation.hash-log";
    public static final String HASH_LOG_ENV = "NTEXUP_SIMULATION_HASH_LOG";

    private static final Map<String, String> CODE_DIGESTS = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * SHA-256 of the jar that holds the given class, so that a solver library rebuilt
     * under an unchanged version string still changes the plan hash. Falls back to the
     * class name when the code is not loaded from a jar (an IDE build).
     */
    public static String codeDigest(Class<?> type) {
        return CODE_DIGESTS.computeIfAbsent(type.getName(), n -> {
            try {
                java.nio.file.Path p = java.nio.file.Paths.get(type.getProtectionDomain().getCodeSource().getLocation().toURI());
                if (java.nio.file.Files.isRegularFile(p)) {
                    byte[] h = java.security.MessageDigest.getInstance("SHA-256").digest(java.nio.file.Files.readAllBytes(p));
                    StringBuilder sb = new StringBuilder();
                    for (byte b : h) {
                        sb.append(String.format("%02x", b));
                    }
                    return sb.toString();
                }
            } catch (Exception ex) {
                // no readable jar: fall back below
            }
            return "unpackaged:" + n;
        });
    }

    /**
     * Adds the code that produces a plan's result to its hash: the jars of the given
     * classes and, for solvers run in a container, the image name.
     */
    public static void addCodeToDigest(Object d, String dockerImage, Class<?>... types) {
        for (Class<?> type : types) {
            addDigestSource(d, ("code:" + codeDigest(type)).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        if (dockerImage != null) {
            addDigestSource(d, ("image:" + dockerImage).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    /**
     * A comma-separated list of plan names: only these plans run, every other plan is
     * handled as in dry-run mode. Lets a deck with heavy solvers be rendered with its
     * cheap ones only.
     * <p>
     * Set by system property {@code ntexup.simulation.only=<names>}
     * or environment variable {@code NTEXUP_SIMULATION_ONLY=<names>}.
     */
    public static final String ONLY_PROPERTY = "ntexup.simulation.only";
    public static final String ONLY_ENV = "NTEXUP_SIMULATION_ONLY";

    public static boolean isSimulationDryRun() {
        String v = System.getProperty(DRY_RUN_PROPERTY);
        if (v == null) {
            v = System.getenv(DRY_RUN_ENV);
        }
        if (v == null) {
            return false;
        }
        v = v.trim();
        return v.isEmpty() || "true".equalsIgnoreCase(v) || "yes".equalsIgnoreCase(v) || "1".equals(v);
    }

    public static boolean isSimulationDryRun(String planName) {
        if (isSimulationDryRun()) {
            return true;
        }
        String only = System.getProperty(ONLY_PROPERTY);
        if (NBlankable.isBlank(only)) {
            only = System.getenv(ONLY_ENV);
        }
        if (NBlankable.isBlank(only)) {
            return false;
        }
        String name = planName == null ? "" : planName.trim();
        for (String s : only.split(",")) {
            if (s.trim().equals(name)) {
                return false;
            }
        }
        return true;
    }

    /**
     * The deck folder: the rendered folder, or the folder of the rendered .ntx file.
     */
    private static java.nio.file.Path deckDir(NTxRendererContext ctx) {
        if (ctx == null || ctx.document() == null || ctx.document().source() == null || !ctx.document().source().path().isPresent()) {
            return null;
        }
        net.thevpc.nuts.io.NPath source = ctx.document().source().path().get();
        return (source.isRegularFile() ? source.parent() : source).toPath().orNull();
    }

    private static String sha256Hex(byte[] bytes) {
        try {
            StringBuilder sb = new StringBuilder();
            for (byte b : java.security.MessageDigest.getInstance("SHA-256").digest(bytes)) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String jsonString(String s) {
        if (s == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.append('"').toString();
    }

    /**
     * Writes {@code <deck dir>/target/run-records/<planName>.record.json}: the plan hash (inputs,
     * code and image), the status, the failures, a digest of every kept native input file
     * ({@link #keepSolverInputs}) and of the result data that feeds the figures, the latter kept
     * beside it as {@code <planName>.results.txt}. A plan that did not run gets a record too, with
     * status "not-run" and no results, so a claim that rests on it shows as unsupported.
     */
    static void writeRunRecord(NTxRendererContext ctx, String planName, NTxSimulationPlan plan, String status,
                               List<String> failures, List<NTxSimulationResult> results) {
        if (planName == null || planName.trim().isEmpty()) {
            return;
        }
        java.nio.file.Path deck = deckDir(ctx);
        if (deck == null) {
            return;
        }
        String name = planName.trim();
        try {
            java.nio.file.Path dir = deck.resolve("target").resolve("run-records");
            java.nio.file.Files.createDirectories(dir);
            StringBuilder json = new StringBuilder("{\n");
            json.append("  \"plan\": ").append(jsonString(name)).append(",\n");
            json.append("  \"planClass\": ").append(jsonString(plan.getClass().getSimpleName())).append(",\n");
            json.append("  \"planHash\": ").append(jsonString(plan.hash())).append(",\n");
            json.append("  \"status\": ").append(jsonString(status)).append(",\n");
            json.append("  \"finished\": ").append(jsonString(java.time.Instant.now().toString())).append(",\n");
            json.append("  \"failures\": [");
            if (failures != null) {
                for (int i = 0; i < failures.size(); i++) {
                    json.append(i == 0 ? "" : ", ").append(jsonString(failures.get(i)));
                }
            }
            json.append("],\n");
            java.nio.file.Path resultsFile = dir.resolve(name + ".results.txt");
            if (results != null) {
                StringBuilder data = new StringBuilder();
                for (NTxSimulationResult res : results) {
                    NElement e = res.toPlotElement();
                    data.append(res.name()).append('\n').append(e == null ? "" : e.toString()).append('\n');
                }
                byte[] bytes = data.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                java.nio.file.Files.write(resultsFile, bytes);
                json.append("  \"results\": {\"file\": ").append(jsonString(resultsFile.getFileName().toString()))
                        .append(", \"sha256\": ").append(jsonString(sha256Hex(bytes))).append("},\n");
            } else {
                java.nio.file.Files.deleteIfExists(resultsFile);
                json.append("  \"results\": null,\n");
            }
            json.append("  \"nativeInputs\": {");
            java.nio.file.Path inputs = deck.resolve("target").resolve("solver-inputs").resolve(name);
            if (results != null && java.nio.file.Files.isDirectory(inputs)) {
                List<java.nio.file.Path> files = new ArrayList<>();
                try (java.util.stream.Stream<java.nio.file.Path> s = java.nio.file.Files.walk(inputs)) {
                    s.filter(java.nio.file.Files::isRegularFile).sorted().forEach(files::add);
                }
                for (int i = 0; i < files.size(); i++) {
                    java.nio.file.Path f = files.get(i);
                    json.append(i == 0 ? "\n    " : ",\n    ").append(jsonString(inputs.relativize(f).toString()))
                            .append(": ").append(jsonString(sha256Hex(java.nio.file.Files.readAllBytes(f))));
                }
                json.append(files.isEmpty() ? "" : "\n  ");
            }
            json.append("}\n}\n");
            java.nio.file.Files.write(dir.resolve(name + ".record.json"), json.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception ex) {
            ctx.log(NMsg.ofC("[%s] could not write run record: %s", name, ex.toString()).asWarning());
        }
    }

    private static synchronized void logPlanHash(NTxRendererContext rendererContext, String planName, NTxSimulationPlan plan) {
        String name = NStringUtils.firstNonBlank(planName, plan.id());
        rendererContext.log(NMsg.ofC("[%s][%s] plan hash %s", plan.getClass().getSimpleName(), name, plan.hash()));
        String path = System.getProperty(HASH_LOG_PROPERTY);
        if (NBlankable.isBlank(path)) {
            path = System.getenv(HASH_LOG_ENV);
        }
        if (NBlankable.isBlank(path)) {
            return;
        }
        String line = name + "\t" + plan.getClass().getSimpleName() + "\t" + plan.hash() + "\n";
        try {
            java.nio.file.Files.write(java.nio.file.Paths.get(path.trim()), line.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (java.io.IOException ex) {
            rendererContext.log(NMsg.ofC("unable to write plan hash log %s : %s", path, ex).asError(ex));
        }
    }

    public static NOptional<NTxNumberElement3> findSceneSize(NTxNode scene3D, NTxResolutionContext context) {
        NOptional<NTxProp> sceneRealSizeP = scene3D.getProperty("real-size");
        if (!sceneRealSizeP.isPresent()) {
            context.log(NMsg.ofC("missing scene real-size in %s", scene3D).asError());
            return null;
        }
        NTxNumberElement3 sceneSize = NTx3DUtils.resolveSize3D(sceneRealSizeP.get().getValue(), context);
        if (sceneSize == null) {
            return NOptional.<NTxNumberElement3>ofError(NMsg.ofC("missing scene real-size in %s", scene3D).asError()).withDefault(() -> NTxNumberElement3.ofOne());
        }
        return NOptional.of(sceneSize);
    }

    public static NOptional<NTxNumberElement3> findScenePosition(NTxNode scene3D, NTxResolutionContext context) {
        NOptional<NTxProp> sceneRealSizeP = scene3D.getProperty("real-position");
        if (!sceneRealSizeP.isPresent()) {
            context.log(NMsg.ofC("missing scene real-position in %s", scene3D).asError());
            return null;
        }
        NTxNumberElement3 sceneSize = NTx3DUtils.resolveSize3D(sceneRealSizeP.get().getValue(), context);
        if (sceneSize == null) {
            return NOptional.<NTxNumberElement3>ofError(NMsg.ofC("missing scene real-position in %s", scene3D).asError())
                    .withDefault(() -> NTxNumberElement3.ofZero());
        }
        return NOptional.of(sceneSize);
    }

    public static boolean isNamedTupleOrUplet(NElement e) {
        if (e == null) return false;
        try {
            java.lang.reflect.Method m = e.getClass().getMethod("isNamedTuple");
            return (Boolean) m.invoke(e);
        } catch (Throwable ex1) {
            try {
                java.lang.reflect.Method m = e.getClass().getMethod("isNamedUplet");
                return (Boolean) m.invoke(e);
            } catch (Throwable ex2) {
                return false;
            }
        }
    }

    public static boolean isTuple(NElement e) {
        if (e == null) return false;
        try {
            java.lang.reflect.Method m = e.getClass().getMethod("isTuple");
            return (Boolean) m.invoke(e);
        } catch (Throwable ex1) {
            try {
                java.lang.reflect.Method m = e.getClass().getMethod("isUplet");
                return (Boolean) m.invoke(e);
            } catch (Throwable ex2) {
                return false;
            }
        }
    }

    @SuppressWarnings("unchecked")
    public static List<NElement> getTupleChildren(NElement e) {
        if (e == null) return Collections.emptyList();
        try {
            java.lang.reflect.Method m = e.getClass().getMethod("params");
            return (List<NElement>) m.invoke(e);
        } catch (Throwable ex1) {
            try {
                java.lang.reflect.Method m = e.getClass().getMethod("asTuple");
                NOptional opt = (NOptional) m.invoke(e);
                if (opt != null && opt.isPresent()) {
                    Object t = opt.get();
                    return (List<NElement>) t.getClass().getMethod("params").invoke(t);
                }
            } catch (Throwable ex2) {
                try {
                    java.lang.reflect.Method m = e.getClass().getMethod("asUplet");
                    NOptional opt = (NOptional) m.invoke(e);
                    if (opt != null && opt.isPresent()) {
                        Object t = opt.get();
                        return (List<NElement>) t.getClass().getMethod("params").invoke(t);
                    }
                } catch (Throwable ex3) {
                    // ignore
                }
            }
        }
        return Collections.emptyList();
    }

    public static NElement ofNamedTupleOrUplet(String name, NElement... items) {
        try {
            java.lang.reflect.Method m = NElement.class.getMethod("ofNamedTuple", String.class, NElement[].class);
            return (NElement) m.invoke(null, name, items);
        } catch (Throwable e) {
            try {
                java.lang.reflect.Method m = NElement.class.getMethod("ofNamedUplet", String.class, NElement[].class);
                return (NElement) m.invoke(null, name, items);
            } catch (Throwable ex) {
                throw new RuntimeException(ex);
            }
        }
    }

    public static NElement doRender(NTxRendererContext rendererContext, NTxStrSimulationQueryFactory ctx) {
        NTxNode node = rendererContext.node();
        NTxSimulationRunningProcess existing = (NTxSimulationRunningProcess) node.getUserObject("mw-simulation-process").orNull();
        if (existing != null) {
            if (!rendererContext.isAnimate() && !existing.isDone()) {
                existing.getResult();
            }
            return NElement.ofName("NTxSimulationRunningProcess")
                    .builder()
                    .addAnnotation("@reference", NElement.ofPair("scope", NElement.ofString("mw-simulation")), NElement.ofPair("id", existing.id()))
                    .build();
        }
        NElement raw = rendererContext.node().getRaw();
        List<NElement> paramsList = null;
        if (raw != null) {
            paramsList = getTupleChildren(raw);
        }
        if (paramsList == null || (paramsList.isEmpty() && !isNamedTupleOrUplet(raw))) {
            rendererContext.log(NMsg.ofC("unable to resolveQueries from node : %s", rendererContext.node()));
            return null;
        }
        String callName = rendererContext.node().name();
        NTxFunctionCallContext args = rendererContext.engine().createFunctionArgs(
                callName,
                paramsList != null ? paramsList.toArray(new NElement[0]) : new NElement[0],
                rendererContext
        );
        String planName = null;
        for (NTxFunctionArg arg : args.args()) {
            NElement a = arg.eval();
            if (a.isNamedPair()) {
                NPairElement np = a.asNamedPair().get();
                switch (NTxUtils.uid(np.key().asStringValue().orElse(""))) {
                    case "name": {
                        NOptional<String> vv = args.scopedContext().evalExpression(np.value())
                                .flatMap(x -> x.asStringValue());
                        planName = vv.orElse(planName);
                        break;
                    }
                }
            }
        }

        String planId = "hw" + UUID.randomUUID().toString().replace("-", "");

        NTxSimulationPlan plan = ctx.newInstance(planId, planName, args);
        if (plan == null) {
            return null;
        }
        for (NTxFunctionArg arg : args.args()) {
            NElement a = arg.eval();
            if (a.isNamedPair()) {
                NPairElement np = a.asNamedPair().get();
                switch (NTxUtils.uid(np.key().asStringValue().orElse(""))) {
                    case "results": {
                        NOptional<NElement> vv = args.scopedContext().evalExpression(np.value());
                        if (vv.isPresent()) {
                            NElement nElement = vv.get();
                            if (nElement.isListContainer()) {
                                for (NElement child : nElement.asListContainer().get().children()) {
                                    String solverName = null;
                                    String computeName = null;
                                    List<NElement> body = null;
                                    if (child.isNamedPair()) {
                                        NPairElement cnp = child.asNamedPair().get();
                                        computeName = cnp.key().asStringValue().get();
                                        NElement element = cnp.value();
                                        if (element.isListContainer() && element.isNamed()) {
                                            solverName = element.asNamed().get().name().get();
                                            body = element.asListContainer().get().children();
                                        } else if (element.isName()) {
                                            solverName = element.asStringValue().get();
                                        }
                                    } else if (child.isNamedListContainer()) {
                                        computeName = child.asNamed().get().name().get();
                                        solverName = child.asNamed().get().name().get();
                                        body = child.asListContainer().get().children();
                                    } else if (child.isAnyStringOrName()) {
                                        solverName = child.asStringValue().get();
                                        computeName = solverName;
                                    } else {
                                        args.log(NMsg.ofC("unsupported result %s", child));
                                    }
                                    if (solverName != null) {
                                        NTxSolverRun item = plan.add(computeName, solverName);
                                        if (item != null) {
                                            if (body != null) {
                                                for (NElement e : body) {
                                                    if (e.isNamedPair()) {
                                                        NPairElement p = e.asPair().get();
                                                        String n = p.key().asStringValue().get();
                                                        item.add(NTxUtils.uid(n), p.value());
                                                    }
                                                }
                                            }
                                            item.compile();
                                        }
                                    }
                                }
                            }
                        }
                        break;
                    }
                }
            }
        }
        NTxSimulationRunner t = rendererContext.engine().computeIfAbsent(NTxSimulationRunner.class.getName(), s -> new NTxSimulationRunner()).get();
        plan.compile();
        final String effectivePlanName = planName;
        logPlanHash(rendererContext, planName, plan);
        NTxSimulationRunningProcess r = isSimulationDryRun(planName) ? t.add(() -> {
            publishSolverStatus(rendererContext, effectivePlanName, Collections.singletonList("dry-run"));
            writeRunRecord(rendererContext, effectivePlanName, plan, "not-run", Collections.singletonList("dry-run"), null);
            return new NTxSimulationResultsImpl(new ArrayList<>());
        }, plan) : t.add(() -> {
            NTxChronometer ch = NTxChronometer.of();
            NMsg prefix0 = NMsg.ofC("[%s][%s]", plan.getClass().getSimpleName(), plan.id());
            rendererContext.log(NMsg.ofC("%s start simulation", prefix0));
            List<NTxSolverListener> solverListeners = plan.solverListeners();
            for (NTxSolverListener solverListener : solverListeners) {
                solverListener.onStart(rendererContext, plan);
            }
            List<NTxSimulationResult> allResults = new ArrayList<>();
            boolean anyError = false;
            List<String> failedActions = new ArrayList<>();
            List<NTxSolverRun> runs = plan.runs();
            for (NTxSolverRun item : runs) {
                item.beforeAll();
            }
            for (NTxSolverRun item : runs) {
                NTxChronometer chi = NTxChronometer.of();
                String itemOut = item.outputName() != null ? item.outputName().trim() : "";
                String itemSolv = item.solverName() != null ? item.solverName().trim() : "";
                String actionName = !itemOut.isEmpty() ? itemOut : itemSolv;
                if (!actionName.equals(itemSolv)) {
                    actionName = itemSolv + "/" + actionName;
                }
                NMsg prefix = NMsg.ofC("[%s][%s][%s]", plan.getClass().getSimpleName(), plan.id(), actionName);
                rendererContext.log(NMsg.ofC("%s start", prefix));
                try {
                    List<NTxSimulationResult> results = item.execute();
                    if (results != null) {
                        for (NTxSimulationResult result : results) {
                            allResults.add(result);
                            processResult(result, rendererContext);
                        }
                    }
                    rendererContext.log(NMsg.ofC("%s finished", prefix).withDurationMillis(chi.stop().durationMs()));
                } catch (Exception ex) {
                    anyError = true;
                    failedActions.add(actionName + ": " + ex.getMessage());
                    rendererContext.log(NMsg.ofC("%s error : %s", prefix, ex).withDurationMillis(chi.stop().durationMs()).asError(ex));
                }
            }
            for (NTxSolverRun item : runs) {
                item.afterAll();
            }
            publishSolverStatus(rendererContext, effectivePlanName, anyError ? failedActions : null);
            writeRunRecord(rendererContext, effectivePlanName, plan, anyError ? "failed" : "ok", failedActions, allResults);
            if (anyError) {
                for (NTxSolverListener solverListener : solverListeners) {
                    solverListener.onFinish(rendererContext, plan, true, null);
                }
                rendererContext.log(NMsg.ofC("%s finished simulation with error", prefix0).withDurationMillis(ch.stop().durationMs()).asError());
                if (isFailOnSimulationError()) {
                    throw new IllegalStateException(prefix0 + " failed: " + String.join("; ", failedActions));
                }
            } else {
                for (NTxSolverListener solverListener : solverListeners) {
                    solverListener.onFinish(rendererContext, plan, false, null);
                }
                rendererContext.log(NMsg.ofC("%s finished simulation", prefix0).withDurationMillis(ch.stop().durationMs()));
            }
            if (effectivePlanName != null && !effectivePlanName.trim().isEmpty()) {
                rendererContext.compiledDocument().dependencyGraph().notifyBindingUpdated(effectivePlanName.trim());
            }
            if (rendererContext.isAnimate()) {
                rendererContext.repaint();
            }
            return new NTxSimulationResultsImpl(allResults);
        }, plan);

        node.setUserObject("mw-simulation-process", r);
        rendererContext.compiledDocument().registerTask(NStringUtils.firstNonBlank(planName, plan.getClass().getSimpleName()), r.future());
        if (planName != null && !planName.trim().isEmpty()) {
            String pName = planName.trim();
            NTxFutureObj futureObj = new NTxFutureObj(pName, r.future(), () -> {
                r.getResult();
                NTxObj obj = rendererContext.compiledDocument().getGlobalObject(pName).orNull();
                if (obj != null && !(obj instanceof NTxFutureObj)) {
                    return obj;
                }
                return null;
            });
            rendererContext.compiledDocument().registerFuture(futureObj);
            rendererContext.compiledDocument().setGlobalObject(pName, futureObj);
            rendererContext.compiledDocument().registerProgressBinding(pName, futureObj);
            // Seeded empty so that a slide rendered while the plan is still
            // running shows a clean legend; an unbound ${x_status} interpolates
            // to its own literal text, which reads as a failure on every curve.
            publishSolverStatus(rendererContext, pName, null);
            NTxSolverMetrics.seed(rendererContext, pName);
        }

        if (!rendererContext.isAnimate()) {
            r.getResult();
        }

        return NElement.ofName("NTxSimulationRunningProcess")
                .builder()
                .addAnnotation("@reference", NElement.ofPair("scope", NElement.ofString("mw-simulation")), NElement.ofPair("id", r.id()))
                .build();
    }

    /**
     * Publishes {@code <planName>_status} as a document global so a slide can
     * annotate its own curves with the outcome of the solver that feeds them.
     * The string is empty when every run produced a result, which keeps healthy
     * legends untouched; a failed solver yields an empty result set and would
     * otherwise render as blank axes indistinguishable from a broken plot.
     */
    static void publishSolverStatus(NTxRendererContext rendererContext, String planName, List<String> failedActions) {
        if (planName == null || planName.trim().isEmpty()) {
            return;
        }
        String key = planName.trim() + "_status";
        String value = "";
        if (failedActions != null && !failedActions.isEmpty()) {
            String reason = String.join("; ", failedActions);
            if (reason.length() > 90) {
                reason = reason.substring(0, 87) + "...";
            }
            value = planName.trim() + " — " + reason + "; ";
        }
        rendererContext.compiledDocument().setGlobalObject(key, NTxObjs.elem(NElement.ofString(value)));
        rendererContext.compiledDocument().dependencyGraph().notifyBindingUpdated(key);
    }

    public static void processResult(NTxSimulationResult result, NTxRendererContext rendererContext) {
        if (result == null) {
            return;
        }
        Boolean autoPlot = NTxValueByType.getBoolean(rendererContext, "auto-plot").orNull();
        if (Boolean.TRUE.equals(autoPlot)) {
            NElement element = result.toPlotElement();
            if (element != null && !element.isNull()) {
                if (rendererContext instanceof NTxRendererContext) {
                    rendererContext.renderDetachedNode(element, NTxBounds2D.ofFull());
                }
            }
        }
    }

    public static boolean isSimulationNode(NTxNode child, String name) {
        return hasStyleClass(child, name)
                || hasName(child, name);
    }

    /**
     * A ground node tagged @(infinite) asks for an infinite ground and substrate; untagged, the
     * boxes are a finite board.
     */
    public static boolean isInfiniteGround(NTxNode ground) {
        return hasStyleClass(ground, "infinite");
    }

    /**
     * For solvers whose model has no board edge (layered substrate, line parameters): they cannot
     * honour a finite board, so they say so instead of substituting silently.
     */
    public static void warnIfFiniteGround(NTxNode ground, NTxResolutionContext context, String solver, String model) {
        if (!isInfiniteGround(ground)) {
            context.log(NMsg.ofC("%s: the ground is a finite board (no @(infinite)), but %s has an infinite ground and substrate; the board size is ignored", solver, model).asWarning());
        }
    }

    public static boolean hasName(NTxNode child, String name) {
        String n = child.getName() == null ? "" : child.getName().trim();
        return (n.equalsIgnoreCase(name)
                || NNameFormat.equalsIgnoreFormat(n, name));
    }

    public static boolean hasStyleClass(NTxNode child, String name) {
        return Arrays.stream(child.getStyleClasses()).anyMatch(styleClass -> styleClass.equalsIgnoreCase(name))
                || NNameFormat.equalsIgnoreFormat(child.getName(), name);
    }

    //    public static NObjectElementBuilder createDefaultQueryHashObject(NTxStrSimulationQuery query) {
//        NObjectElementBuilder b = NElement.ofObjectBuilder();
//        b.add("resultType", query.solver.name());
//        b.add("sweep", NElements.of().toElement(query.sweep));
//        return b;
//    }
    public static NElement toPlot2dCurve(NTxSweep sweep, List<Number> numbers) {
        NObjectElementBuilder plot2d = NElement.ofObjectBuilder("plot2d");
        if (sweep == null) {
            sweep = new NTxSweep();
            sweep.count = 1;
            sweep.rangeFrom = 0;
            sweep.rangeTo = 0;
        }
        if (sweep.count != null) {
            plot2d.addParam("x", ofNamedTupleOrUplet("dtimes", NElement.ofNumber(sweep.rangeFrom), NElement.ofNumber(sweep.rangeTo), NElement.ofNumber(sweep.count)));
        } else {
            plot2d.addParam("x", ofNamedTupleOrUplet("dsteps", NElement.ofNumber(sweep.rangeFrom), NElement.ofNumber(sweep.rangeTo), NElement.ofNumber(sweep.step)));
        }
        if (numbers == null || numbers.isEmpty()) {
            numbers = new ArrayList<>(Collections.singletonList(0.0));
        }
        plot2d.add(
                NElement.ofObjectBuilder()
                        .name("curve")
                        .add("y", NElement.ofArray(numbers.stream().map(x -> {
                            double d = 0.0;
                            if (x instanceof net.thevpc.nuts.math.NDoubleComplex) {
                                d = ((net.thevpc.nuts.math.NDoubleComplex) x).absDouble();
                            } else if (x != null) {
                                d = x.doubleValue();
                            }
                            return NElement.ofDouble(d);
                        }).toArray(NElement[]::new)))
                        .build()
        );
        return plot2d.build();
    }

    public static String findSceneGeometryId(NTxFunctionCallContext args) {
        for (NTxFunctionArg arg : args.args()) {
            NElement a = arg.eval();
            if (a.isNamedPair()) {
                NPairElement np = a.asNamedPair().get();
                switch (NTxUtils.uid(np.key().asStringValue().orElse(""))) {
                    case "geometry": {
                        return args.scopedContext().evalExpression(np.value()).flatMap(NElement::asStringValue).orNull();
                    }
                }
            }
        }
        return null;
    }

    public static void addDigestSource(Object digest, byte[] bytes) {
        if (digest == null || bytes == null) {
            return;
        }
        try {
            java.lang.reflect.Method m = digest.getClass().getMethod("source", byte[].class);
            m.invoke(digest, (Object) bytes);
            return;
        } catch (Throwable ignored) {}
        try {
            java.lang.reflect.Method m = digest.getClass().getMethod("addSource", byte[].class);
            m.invoke(digest, (Object) bytes);
            return;
        } catch (Throwable ignored) {}
    }

    /**
     * Copies a solver's work folder to {@code <deck dir>/target/solver-inputs/<planName>}, so
     * the exact files handed to the solver (meshes, scripts, problem files) can be published
     * and rerun with the solver alone, without ntexup. The previous copy is replaced. Bulky
     * solver results that the solver regenerates (GetDP .res / .pre) are skipped.
     */
    public static void keepSolverInputs(NTxRendererContext ctx, String planName, net.thevpc.nuts.io.NPath workDir) {
        if (ctx == null || workDir == null || planName == null || planName.trim().isEmpty()) {
            return;
        }
        try {
            if (ctx.document() == null || ctx.document().source() == null || !ctx.document().source().path().isPresent()) {
                return;
            }
            // the source is the deck folder when a folder is rendered, the .ntx file otherwise
            net.thevpc.nuts.io.NPath source = ctx.document().source().path().get();
            java.nio.file.Path deckDir = (source.isRegularFile() ? source.parent() : source).toPath().orNull();
            java.nio.file.Path src = workDir.toPath().orNull();
            if (deckDir == null || src == null || !java.nio.file.Files.isDirectory(src)) {
                return;
            }
            java.nio.file.Path dst = deckDir.resolve("target").resolve("solver-inputs").resolve(planName.trim());
            if (java.nio.file.Files.exists(dst)) {
                try (java.util.stream.Stream<java.nio.file.Path> s = java.nio.file.Files.walk(dst)) {
                    s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
                }
            }
            try (java.util.stream.Stream<java.nio.file.Path> s = java.nio.file.Files.walk(src)) {
                for (java.nio.file.Path p : (Iterable<java.nio.file.Path>) s::iterator) {
                    String n = p.getFileName().toString();
                    if (n.endsWith(".res") || n.endsWith(".pre")) {
                        continue;
                    }
                    java.nio.file.Path t = dst.resolve(src.relativize(p).toString());
                    if (java.nio.file.Files.isDirectory(p)) {
                        java.nio.file.Files.createDirectories(t);
                    } else {
                        java.nio.file.Files.createDirectories(t.getParent());
                        java.nio.file.Files.copy(p, t, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
        } catch (Exception ex) {
            ctx.log(NMsg.ofC("[%s] could not keep solver inputs: %s", planName, ex.toString()).asWarning());
        }
    }
}
