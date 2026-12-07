# M0 — Exploration report (Smith chart for ntexup)

Date: 2026-12-07

## 1. Existing extension structure and registration

Reference: `ntexup-extension-antennas`, component `dipole-current`.

- Maven module under `scholar-mw/ntexup-hadruwaves-extensions/ntexup-extension-antennas`.
  - `groupId=net.thevpc.ntexup`, `artifactId=ntexup-extension-<name>`,
    `version=1.2.0.0` (the 1.1.0.0 jars are legacy builds still present in `target/`).
  - Depends only on `net.thevpc.ntexup:ntexup-api:1.2.0.0`; `ntexup-engine` is a
    `test` dependency. `maven.compiler.release=17`.
- Registration is a `META-INF/services/net.thevpc.ntexup.api.extension.NTxNodeBuilder`
  file listing one line per builder class. No annotation/magic; the engine loads
  builders through `ServiceLoader`.
- A builder is an `NTxNodeBuilder` whose `build(NTxNodeBuilderContext)` declares:
  `.id("dipole-current")`, `.parseParam().matchesNamedPair(...).end()`,
  `.processChildren(...)` (optional), `.renderComponent(this::render)`.
- Import resolution: decks use
  `import("net.thevpc.ntexup:ntexup-extension-antennas#1.1.0.0")`.
  Nuts resolves the coordinate from `maven-local` (and remote repos); installing the
  module with `mvn install` is enough for a local deck to see it.
- Showcase deck: `scholar-mw/ntexup-hadruwaves-extensions/showcase/` (`main.ntx`,
  `01-styles/*.ntx`, `02-pages/*.ntx`). `main.ntx` declares imports + includes.
  Pages are `agenda-slide(...)` / `body{...}` / `grid(...)` containers. The
  `make-pdf` / `make-images` scripts call `nuts ntexup pdf|image`.
  For local validation I will also render programmatically through
  `DefaultNTxEngine` + `DumpDocumentRenderer` (same approach as
  `TestConnectorDeck`), because the standalone `ntexup` CLI is not installed in this
  environment; the engine jars are in `~/.m2`.

## 2. Reading properties

- Components read runtime properties through
  `NTxValue.of(ctx.computePropertyValue(name).orNull())...` (`Props` helper in
  antennas). `computePropertyValue` resolves inherited styles/classes; plain
  `node.getPropertyValue()` (used by `dipole-current`) does not.
- Typed readers available: `asDouble`, `asInt`, `asBoolean`, `asStringOrName`,
  `asPaint`, `asColor`, `asDoubleArray`, `asStringArray`, `asObjectArray`,
  `asPoint2D`, `asBounds2`.
- **There is no complex number value type in ntexup or in the engine.** The antennas
  extension has its own `phys.Complex2`, but it is not usable from `rf-math`
  (which must have zero ntexup/AWT dependencies).
- Chosen TSON-friendly complex literal (documented in the extension README):
  - absolute impedance: `z:"50+j25"` (Ω, real sign optional; `j` or `i`)
  - normalized impedance: `zn:"2+j1"` (or `z:"2+j1"` with `normalized:true`)
  - absolute admittance: `y:"0.02-j0.01"` (S)
  - normalized admittance: `yn:"1-j0.5"`
  - reflection coefficient: `gamma:"0.2-j0.4"`
  - also accepted: tuple `(50, 25)` and the string forms `"50-j25"`, `"j25"`,
    `"-j25"`, `"50"`.
- `name:` is a common style property parsed by the engine; the node's name is
  available through `node.name()` / `getPropertyValue("name")`. Connectors resolve
  references by walking the geometry index.

## 3. Rendering primitives and backends

`NTxGraphics` exposes `drawLine`, `drawPolyline`, `drawPolygon`, `fillPolygon`,
`drawOval`, `fillOval`, `drawArc`, `drawString`, `setPaint/Color/Stroke/Font`,
`getFontMetrics`, `graphics2D`, `createShape`.

- Screen/image/PDF/HTML all go through a Java2D `Graphics2D` bridge.
- **`drawArc` is integer-quantized** in `NTxGraphicsImpl`
  (`g.drawArc((int)..., (int)start, (int)sweep)`), so it is *not* acceptable for a
  precise chart. The dump renderer records `drawArc` but also cannot fix the
  quantization.
- `drawPolyline` preserves doubles and is recorded by the dump renderer.
  **Decision: every circle/arc is flattened analytically into a polyline**
  (adaptive sagitta error ≤ 0.2 px at the target size). Lines use
  `drawLine`/`drawPolyline`; arrow heads use small polylines or `fillPolygon`.
- Colors are `Paint`; `BasicStroke` with dash arrays works through the Java2D
  bridge and is recorded by the dump renderer.
- Do not rely on Java2D clipping for geometry correctness: the chart computes
  circle/arc intersections analytically and only emits the inside portion. The
  component still clips its own box for safety (`rc.withinClip`).
- The dump renderer is `DumpDocumentRenderer`; `renderDump()` gives components a
  semantic sink (`NTxRenderDump.dump(ctx, kind, NElement)`) so the chart model and
  solver results can be asserted by tests even though the visual output is paint
  primitives.

## 4. Print vs animate

- `rc.isPrint()`: PDF/image/dump static pass.
- `rc.isAnimate()`: host can animate; combine with `rc.isPageShowing()`.
- `rc.pageElapsedSeconds()` is the shared clock; `rc.requestFrame()` /
  `rc.requestAnimationFrame(wants)` drive frames. No component-local timer is
  needed for pure-function animation.
- Existing `dipole-current` pattern: print/static snapshot uses explicit
  properties (`phase-print`), live mode uses the clock and `requestAnimationFrame`.
- For the Smith scenarios: `step`/`progress` properties give a static pure state;
  animate mode derives `t` from the clock; print mode renders every step in its
  final state with numbered badges.

## 5. Children, containers, names

- Containers render children explicitly:
  `for (NTxNode child : ctx.node().children()) ctx.resolveNode(child, bounds).render();`
  (`NTxBlockRenderer`, `NTxGroupBuilder`).
- Child bounds are supplied by the parent; the graphics coordinate system stays in
  page coordinates. A chart can therefore draw its grid, store a `SmithTransform`
  in its node render cache, and then render its children; a layer can read the
  cached transform from the nearest ancestor `smith-chart` (walk `ctx.path()`) or
  from a chart referenced by `chart:"name"` (resolved with
  `ctx.findNodeByProperty("name", ...)`).
- Name resolution rule used by connectors: search the current spine, then siblings
  radially, then the page root; closest/most-specific match wins.

## 6. Geometry registry

- It exists: `NTxGeometryIndex` (`enter/exit/markHidden/resolve/placed`,
  `currentToRoot`) exposed through `NTxRenderSession.geometry()`; the connector
  extension (`ntexup-extension-shapes2d`) uses it.
- The registry indexes **nodes**, not arbitrary chart points (`NTxPlaced` carries a
  node name + bounds). There is no API yet for registering a named chart point.
- Decision for now: the chart registers its own node name and stores a public
  `SmithChartModel` (transform + named Γ points) in the node render cache and in
  the dump payload. A clearly marked extension point
  (`SmithChartModel#namedPoints`) is ready for a future geometry-registry
  integration, but no registry changes are made here.

## 7. Style system

- `@define name(params){...}` templates live in `01-styles`; `styles:{ "*": {...} }`
  rules and style classes are resolved by `ctx.computePropertyValue` and
  `ctx.getColorProperty`.
- Colors/themes: follow the antennas convention (`theme: dark|light`, every color
  is a property with a theme-dependent default; no hard-coded colors in the render
  path). The Smith chart defaults to `theme:"light"` because the showcase deck is a
  light document; every color can be overridden.
- Common properties (`size`, `at`, `font-size`, `line-color`, `background-color`,
  `name`, `padding`, ...) are handled by the engine; custom builders only declare
  their own names.

## 8. Proposed extension layout

New extension: **`ntexup-extension-rf`** (artifact
`net.thevpc.ntexup:ntexup-extension-rf:1.2.0.0`), package
`net.thevpc.ntexup.extension.rf`.

```
ntexup-extension-rf/
  pom.xml
  README.md                 # property reference + conventions
  M0-REPORT.md
  src/main/java/net/thevpc/ntexup/extension/rf/
    math/                   # pure Java, no ntexup/AWT imports
      Complex.java
      SmithConversions.java
      TransmissionLine.java
      StubMath.java
      MatchingSolvers.java + solution records
      LNetworkSolver.java
    chart/                  # ntexup components + reusable painter
      ComplexLiteral.java
      SmithTransform.java
      CircleGeometry.java   # analytic clipping / intersections
      SmithGrid.java
      SmithStyle.java
      SmithChartModel.java
      SmithChartPainter.java
      SmithChartBuilder.java
    layers/                 # smith-point / circle / arc / curve / line-move / series / shunt
    scenario/               # timeline model + single/double stub, quarter wave, L-match, VSWR
  src/main/resources/META-INF/services/net.thevpc.ntexup.api.extension.NTxNodeBuilder
  src/test/java/...         # JUnit 4 (reactor/compiler 17) math + geometry + dump regression
  src/test/resources/*.ntx
```

Layering is enforced by package direction: `math` imports only `java.*`; `chart`
and `layers` import `math` + `ntexup-api`; `scenario` imports all three.
`ntexup-extension-antennas` will later depend on this extension (never the
reverse) for the `antenna-smith` integration.

## 9. Decisions / open questions

- **Name**: `ntexup-extension-rf` with node ids prefixed `smith-`. The user's course
  repo is `scholar-mw`; `rf` was chosen because the chart is used for lines,
  filters, VNA data and amplifiers, not only microwaves. Renaming to
  `ntexup-extension-microwave` is a one-line artifact/package rename if preferred.
- **Version**: 1.2.0.0 (current ntexup API line; matches `mw-simulator` and the
  installed `ntexup-api`).
- **Complex literal**: text form as above (documented); no new TSON value type.
- **Module split**: one Maven module with three packages (`math`, `chart`,
  `scenario`), preserving the required dependency direction; this matches the
  repo's convention of one Maven module per extension.
- **Geometry registry**: no changes now; chart model exposes named points for a
  future adapter.
- **Rendering**: polylines only for curves; `drawArc` is intentionally unused.
- **Naming of the chart value in `mode:"y"`**: physical Γ plane is always used;
  admittance values are plotted at `−Γ_y`, so the y-grid is the z-grid rotated
  180° (as required). This is documented in code and in the README.
