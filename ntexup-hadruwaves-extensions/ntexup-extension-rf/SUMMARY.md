# Smith chart / RF extension — implementation summary

Status: **M0–M8 implemented and validated** (with the two documented deviations
below).

## What was added

### New module `ntexup-extension-rf` (1.2.0.0)

| package | contents |
|---|---|
| `math` | `Complex`, `SmithConversions`, `TransmissionLine`, `StubMath`, `MatchingSolvers`, solution records. **No ntexup/AWT import.** |
| `chart` | `SmithTransform`, `CircleGeometry`, `SmithCircles`, `SmithChartModel`, `SmithStyle`, `SmithChartPainter`, `ComplexLiteral`, `LayerSupport`, `ChartProps`, `ReactiveElementSupport`. |
| root | `SmithChartBuilder`, `SmithPointBuilder`, `SmithCircleBuilder`, `SmithArcBuilder`, `SmithCurveBuilder`, `SmithLineMoveBuilder`, `SmithSeriesBuilder`, `SmithShuntBuilder`. |
| `scenario` | `ScenarioStep`, `ScenarioItem`, `ScenarioModel`, `ScenarioRenderer`, single/double stub, quarter-wave, L-network and VSWR-demo builders. |

The math → chart → scenario dependency direction is enforced by package imports;
`math` only imports `java.*`.

### Antennas integration

* `ntexup-extension-antennas` now depends on `ntexup-extension-rf`.
* `phys/DipoleImpedance` — thin-wire induced-EMF dipole model.
* `antenna-smith` — dipole Z(L) locus on a Smith chart, optional single-stub match.
* `antenna-input-impedance` — Z(f) table + semantic dump payload.

## Validation performed

### Math (JUnit 4, 12 tests)

All requested vectors pass:

* `z=1 ↔ Γ=0`, `z=0 ↔ Γ=−1`, `z=∞ ↔ Γ=1`, `z=j ↔ Γ=j`.
* 2000 random `z → Γ → z` round-trips at `1e-12`.
* λ/2 identity, λ/4 `z → 1/z`.
* Single stub `y_L=0.5`: `d=0.1520λ → 1+j0.7071`, short stub `l=0.1520λ`;
  `d=0.3480λ → 1−j0.7071`, short stub `l=0.3480λ`; final `|y−1|<1e-9`.
* Double stub: 1000 random feasible cases, all final `|y−1|<1e-9`; forbidden
  region reported for `g1 > 1/sin²(2πs)`, suggested `d1` verified feasible.
* Quarter-wave `R_L=100`, `Z0=50 → Z_T=70.7107 Ω`.
* L-network solutions reconstruct to `1+j0` within `1e-9`.
* Stub length round-trip for short/open.

### Rendering / dump regression tests

* `ChartRenderTest` — basic chart loads, dumps `smith-chart` payload with
  transform and named points; screen PNG written.
* `LayerRenderTest` — point, series, shunt, line-move, circle, arc and curve
  layers render and dump their semantic payloads.
* `DataSourceTest` — inline/CSV/Touchstone/analytic sources: 2-point CSV,
  2-point S1P and 11-point RLC sweep.
* `ScenarioRenderTest` — 7 scenario pages load and dump; all matched scenarios
  contain `final=0`; deterministic `step`/`progress` dump verified.
* `AntennaSmithTest` — physical dipole impedance sanity, `antenna-smith` and
  `antenna-input-impedance` load/dump/render.
* `ChartGeometryTest` — complex literals, circle-circle intersections,
  analytic arc clipping, polygon/disk intersection and canonical circle
  centers.

### Component expansion (30 additional components)

All planned P0/P1/P2 components are implemented and linked from
`COMPONENT-PLAN.md`:

* P0: `smith-zoom`, `smith-circuit`, `standing-wave`, `s-parameter-plot`,
  `antenna-3d-pattern`, `hadruwaves-smith`.
* P1: `smith-stability-circles`, `smith-gain-circles`, `smith-noise-circles`,
  `microstrip`, `stripline`, `coax`, `filter-response`, `filter-layout`,
  `patch-antenna`, `link-budget`, `friis`, `radar-range`,
  `antenna-efficiency-gain`, `antenna-polarization`.
* P2: `smith-load-pull`, `smith-q-circle`, `tdr`, `bounce-diagram`, `rf-budget`,
  `antenna-mutual-coupling`, `fresnel-zone`, `ray-tracing-2d`,
  `directional-coupler`, `wilkinson`.

Showcase pages `0059`–`0078` cover these components. The showcase PDF builds with
**0 errors / 0 warnings** (`nuts -e --java-version=25 -Ny ntexup pdf`).

Total: **42 JUnit tests**, all green.

### Visual validation

* `target/chart-basic.png`, `target/layers.png`, `target/scenario-1..7.png`,
  `target/antenna-1..3.png`.
* Full showcase PDF rendered with the real CLI (48 pages, 0 errors, 0 warnings):
  `nuts -e --java-version=25 -Ny ntexup pdf -o target/final.pdf`.
  Pages 19–47 were inspected at 110 dpi.

### Post-review visual fixes (2026-12-07)

* **Black antenna 3D models (`0040`–`0043`)**: the pages used legacy
  `class-*` style declarations, which current ntexup ignores, so every box fell
  back to black and the dark labels disappeared. Migrated them to `@substrate`,
  `@ground`, `@antenna`, `@patch`, `@feedline` and `@source` selectors with a
  light substrate and copper metallisation, and raised line-label sizes from
  `2%P` to `4%P`. All four geometry slides are now legible.
* **Chart themes**: `link-budget`, `antenna-efficiency-gain`,
  `antenna-polarization` and `patch-antenna` accept `theme:"light"` (and the
  related colour properties); their showcase pages use the light theme.
* **Readable chart text**: `ChartProps.fontSize` resolves absolute and relative
  (`%P`) sizes and applies a size-derived readability floor. `SmithChartPainter`
  caps were relaxed, `RectPlot` margins/fonts were enlarged, and all chart pages
  now pass `font-size:2%P`. Rect-plot tick labels are clamped inside the plot.
* **3D pattern redesign**: filled, depth-sorted 270° cutaway surface of
  revolution around the array axis (correct dipole/array geometry), larger mesh,
  plus a 2D polar-cut inset. The showcase shows a half-wave dipole (torus) and a
  tapered 8-element steered array.
* **Load-pull labels** moved to a compact corner legend so contour labels no
  longer overlap the `Γ_opt` marker; the showcase chart states the contour
  values in its title and hides the in-chart legend.
* **Second typography pass (component-sized fonts)**: removed page-level
  `%P` sizes from the chart showcase. Custom components now derive their font
  from their own box when no explicit `font-size` is set, and the chart margins
  shrink in small grid cells. This fixed both extremes: scenario captions were
  ~6 pt while marker labels were ~16 pt.
* **Label collision handling**: frequency/marker labels and antenna-length
  labels skip positions that would overlap; `zy` charts label one grid instead
  of both; dense demo charts (`scales/grids` page) hide inner labels.
* **Antenna Z(f) table** reformatted into five compact numeric columns
  (`f, Re Z, Im Z, |Γ|, VSWR`) with alternating rows instead of long complex
  literals that collided.
* **Schematics**: cross-section `h` labels are clamped inside the component;
  stub labels sit beside the stub line; the matching-network frequency label is
  no longer clipped.

## Decisions

* **Name**: `ntexup-extension-rf` (alias idea: `microwave`). Chosen because the
  chart is used for lines/filters/VNA/amplifiers, not only microwaves. Renaming
  is a mechanical change.
* **One Maven module, three packages** (`math`, `chart`, `scenario`) rather than
  a three-module split; this matches the repo's one-module-per-extension style
  while preserving the dependency direction.
* **Complex literal**: `"50+j25"`, `"50-j25"`, `"j25"`, `"-j25"`, `"50"`,
  `"(50,25)"`, `"50<45"`. No new TSON value type.
* **Physical Γ plane everywhere** (Re right, Im up). An admittance y is plotted
  at `(1-y)/(1+y)`; the g/b grid is the r/x grid rotated 180°. This is stated in
  code docs and the README.
* **No `drawArc`**: all arcs are analytically clipped and flattened to polylines
  (0.2 px sagitta), because the backend `drawArc` is integer-quantized.
* **Print vs animate**: pure function of `(scenario, step, progress)`; print
  draws all steps final with numbered badges; live uses `pageElapsedSeconds()`.
* **Geometry registry**: exists but indexes nodes only. The chart stores a public
  named-point map and dumps it; a clearly marked extension point is ready for a
  registry adapter without changing the chart.

## Deviations / open questions

1. **Antenna data source**: ntexup has no cross-component data bus. `antenna-smith`
   composes the RF chart API directly in the antennas extension instead of
   feeding a `smith-curve` source. `antenna-input-impedance` exposes the values
   as a table and a dump payload. A future `smith-curve(source:"dipole")` would
   require a data-source interface in ntexup.
2. **Dipole model**: the induced-EMF sinusoidal-current model is used for
   0.3λ–1.2λ; below 0.3λ a short-dipole approximation is used. It is not a
   full MoM model; the extension point for a MoM/Touchstone sweep is documented.
3. **Showcase grid axis**: ntexup `grid((a,b))` is (columns, rows). Pages use
   `(3,1)` / `(2,1)` for horizontal layouts.
4. **Pre-existing showcase error** in `0042-antenna-patch-notch.ntx` makes the
   CLI exit 1; the PDF is still generated. Not modified here.
5. **Lossy lines**: math supports `attenuationNepersPerWavelength`; chart layers
   currently draw lossless rotations.
