# Component expansion plan — RF / antennas / related fields

Status: **all 30 components implemented** (last update 2026-12-07). Each has a
builder registered in `META-INF/services`, a showcase page, and a test where the
math is non-trivial.

Status legend: `[ ]` TODO, `[~]` in progress, `[x]` done.
Every done component must have: (1) a builder registered in
`META-INF/services`, (2) a showcase entry, (3) a smoke/regression test where
the math is non-trivial.

## P0 — highest teaching value

- [x] `smith-zoom` — zoomed inset of a chart region, with named points/curves.
- [x] `smith-circuit` — line + stub / L-network physical schematic panel.
- [x] `standing-wave` — |V(z)| / |I(z)|, VSWR, minima/maxima on a line.
- [x] `s-parameter-plot` — rectangular S11/S21 dB/phase from Touchstone/CSV.
- [x] `antenna-3d-pattern` — 3D gain surface (wireframe/shaded) from array/dipole.
- [x] `hadruwaves-smith` — Hadruwaves/Touchstone/CSV export on a Smith chart.

## P1 — strong course coverage

- [x] `smith-stability-circles` — source/load stability circles from S-params.
- [x] `smith-gain-circles` — constant gain / MAG/MSG circles.
- [x] `smith-noise-circles` — constant noise-figure circles.
- [x] `microstrip` — cross-section + Z0/εeff calculator.
- [x] `stripline` — cross-section + Z0 calculator.
- [x] `coax` — cross-section + Z0 calculator.
- [x] `filter-response` — Butterworth/Chebyshev low/high/band response.
- [x] `filter-layout` — stub / LC ladder schematic.
- [x] `patch-antenna` — parametric patch top view + dimensions.
- [x] `link-budget` — TX/RX link budget table and margin.
- [x] `friis` — free-space path loss vs distance.
- [x] `radar-range` — radar equation range/power plot.
- [x] `antenna-efficiency-gain` — efficiency / realized gain vs frequency or length.
- [x] `antenna-polarization` — polarization ellipse, axial ratio, Poincaré view.

## P2 — advanced / specialised

- [x] `smith-load-pull` — load-pull power/PAE contours.
- [x] `smith-q-circle` — constant-Q arcs/circles.
- [x] `tdr` — time-domain reflectometry step/impulse trace.
- [x] `bounce-diagram` — lattice/bounce diagram for transients.
- [x] `rf-budget` — NF/gain/IP3/P1dB cascade table and bars.
- [x] `antenna-mutual-coupling` — S21 vs spacing and coupling heatmap.
- [x] `fresnel-zone` — Fresnel ellipse / clearance diagram.
- [x] `ray-tracing-2d` — 2D rays with ground reflection.
- [x] `directional-coupler` — schematic + coupling/isolation table.
- [x] `wilkinson` — schematic + S-parameter table.

## Implementation order

P0 → P1 → P2, one component at a time, commit per component/group.

## Post-review visual fixes (2026-12-07)

- [x] Antenna 3D geometry pages `0040`–`0043`: replaced unsupported legacy
  `class-*` style declarations with `@substrate`/`@ground`/`@antenna`/`@patch`/
  `@feedline`/`@source` selectors, switched to a light substrate with copper
  metallisation, and enlarged dimension labels (`2%P` → `4%P`).
- [x] Light-theme support on `link-budget`, `antenna-efficiency-gain`,
  `antenna-polarization`, `patch-antenna`; their showcase pages switched to
  `theme:"light"` so they are readable on the white template.
- [x] Relative font sizing: `ChartProps.fontSize` accepts `%P`/absolute values
  and applies a component-size readability floor; all chart showcase pages use
  `font-size:2%P`; Smith-chart and rectangular-plot labels enlarged.
- [x] `antenna-3d-pattern` redesigned as a filled, depth-sorted 270° cutaway
  surface of revolution (correct dipole/array geometry) + 2D polar-cut inset.
- [x] Load-pull contour labels moved to a corner legend to avoid overlap.

## Typography balance pass (2026-12-07)

- [x] Removed page-level `%P` font sizes from chart showcase pages; custom
  components now size text from their own box unless an explicit `font-size` is
  given.
- [x] Adaptive Smith-chart margins in small grid cells; minimum label/scale
  sizes; `zy` mode labels only the impedance grid.
- [x] Collision skipping for frequency, marker and antenna-length labels.
- [x] Scenario captions and panel text no longer clamp to ~6 pt.
- [x] `antenna-input-impedance` table uses compact columns (`f`, `Re Z`, `Im Z`,
  `|Γ|`, `VSWR`) with alternating rows.
- [x] Cross-section, stub-matching and Fresnel labels clamped/offset so they are
  not clipped or struck through.
- [x] Load-pull showcase title carries the contour values; in-chart legend
  hidden to avoid overlap.
