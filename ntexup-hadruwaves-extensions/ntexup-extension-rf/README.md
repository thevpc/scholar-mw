# ntexup-extension-rf — Smith chart, matching and scenarios

`ntexup-extension-rf` adds a full Smith chart, generic Γ-plane layers, frequency
sweeps and animated matching scenarios to ntexup. The math package is pure Java
and unit-tested; the chart is a thin, backend-independent view over it.

```tson
import("net.thevpc.ntexup:ntexup-extension-rf#1.2.0.0")
```

## Conventions (used everywhere)

* Γ plane: Re(Γ) to the right, Im(Γ) upwards.
* Moving **toward the generator** rotates Γ clockwise:
  `Γ(d) = Γ_L · e^{-j4πd}`, `d` in wavelengths.
* Moving toward the load is counter-clockwise.
* The chart position of an admittance `y` is the physical Γ of `z = 1/y`:
  `Γ = (1-y)/(1+y) = -Γ_y`. The g/b grid is therefore the r/x grid rotated 180°.
* Normalized values use `z0` (default 50 Ω). Absolute impedances are written with
  `z`/`y`, normalized ones with `zn`/`yn`.
* Complex literal syntax: `"50+j25"`, `"50-j25"`, `"j25"`, `"-j25"`, `"50"`,
  `"(50,25)"`, polar `"50<45"` (degrees). `i` is accepted for `j`.
* Sizes in ntexup are percentages of the parent (`size:(100,100)` fills the
  cell, `size:(50,50)` is half). Put components in a `grid`/`row`/`column` to
  control their pixel size.

## Components

### `smith-chart`

```tson
smith-chart(z0:50 size:(100,100) mode:"z" grid:"standard")
smith-chart(mode:"zy" outer-scales:"all" show-vswr-scale:true)
```

| property | default | meaning |
|---|---|---|
| `z0` | 50 | reference impedance (Ω) |
| `mode` | `"z"` | `"z"`, `"y"`, `"zy"` (both grids) |
| `grid` | `"standard"` | `"coarse"`, `"standard"`, `"fine"`, `"none"` |
| `r-values`, `x-values`, `g-values`, `b-values` | — | explicit grid lists |
| `extent` | `"unit"` | `"unit"` or `"extended"` (|Γ| > 1) |
| `gamma-max` | 1 / 2 | boundary radius for extended charts |
| `labels` | true | grid labels |
| `label-max` | 10 | largest x/b value labelled |
| `outer-scales` | `"wtg"` | any of `wtg`, `wtl`, `angle`, `all`, `none` |
| `show-wtg`, `show-wtl`, `show-angle` | — | individual overrides |
| `show-real-axis` | true | real axis |
| `show-vswr-scale` | false | VSWR scale below the chart |
| `scale-step`, `scale-label-step` | 0.05 / 0.125 | outer scale ticks |
| `title` | — | chart title |
| `chart-padding`, `scale-margin` | 10 / 34 | layout margins |
| `theme` | `"light"` | `"light"` or `"dark"` |
| `bg`, `outer-color`, `r-color`, `x-color`, `g-color`, `b-color`, `label-color`, `scale-color`, `axis-color`, `text-color`, `point-color`, `curve-color`, `highlight-color`, `accent-color`, `muted-color`, `auxiliary-color`, `forbidden-color` | theme | every colour |
| `outer-width`, `grid-width`, `highlight-width`, `curve-width`, `font-size`, `label-size`, `scale-size`, `marker-size`, `dash-length` | — | strokes/fonts |

An explicit `font-size` on the component wins. When it is absent, builders derive
the size from the component box (roughly 4% of the shorter side, clamped to
10–16 units). This is deliberately preferred over page-level `%P` values for
canvas-rendered charts: the chart scales with its grid cell, but inherited
theme percentages cannot shrink or blow up the labels. `label-size` and
`scale-size` override the individual chart label classes.

Charts default to `theme:"light"` to match the white slide template; pass
`theme:"dark"` (and optionally `bg`) for the RF-instrument look. Antenna
schematic components accept the same `theme` / `text-color` / `bg` properties.

Rendering uses **polylines only** for arcs (analytic circle/clip intersection,
0.2 px sagitta); `drawArc` is intentionally not used because its backend version
is integer-quantized.

Layers are children of a chart and share its transform. They can also reference a
chart by name (`chart:"my-chart"`) and reference named points (`from:"P1"`).
A point is registered under its node `name` (or `register:"..."`).

### `smith-point`

```tson
smith-point(zn:"2+j1" label:"Z_L" marker:"square" color:"#c00")
```

`z`, `zn`, `y`, `yn`, `gamma` (one of); `label`, `label-position`
(`top-left`, `top-right`, `bottom-left`, `bottom-right`, `center`), `label-dx`,
`label-dy`, `label-color`, `label-size`; `marker`
(`circle`, `square`, `diamond`, `triangle`, `cross`, `dot`), `marker-size`,
`color`, `stroke-color`, `register`, `show-value`, `value-format`
(`auto`/`z`/`y`/`gamma`).

### `smith-circle`

```tson
smith-circle(kind:"vswr" value:2.5 dashed:true)
smith-circle(kind:"r" value:1 highlight:true)
smith-circle(kind:"custom" center:(0,0) radius:0.5)
```

`kind`: `r`, `x`, `g`, `b`, `vswr`, `gamma`, `custom`; `value`, `center`,
`radius`, `color`, `width`, `dashed`, `highlight`, `clip`.

### `smith-arc`

```tson
smith-arc(from:"P1" to:"P2" on:"vswr" direction:"cw" arrow:true)
smith-arc(from:"P1" to:(0,0) on:"g" color:"#f80")
```

`from`, `to` (Γ literal or named point), `on` (`gamma`, `vswr`, `r`, `x`, `g`,
`b`, `custom`), `value`, `center`, `radius`, `direction`
(`cw`/`ccw`/`short`), `arrow`, `color`, `width`, `dashed`, `register`, `clip`.

### `smith-curve`

```tson
smith-curve(kind:"z" data:"50+j0;50+j50;100+j50" marker-every:1)
smith-curve(source:"rlc-series" r:10 l:5e-9 c:2e-12
            freq-start:1e9 freq-stop:3e9 freq-count:81)
smith-curve(csv:"sweep.csv" kind:"z")
smith-curve(touchstone:"antenna.s1p" parameter:"S11")
```

Data: `data`, `z-data`, `y-data`, `gamma-data`, `kind` (`z`, `zn`, `y`, `yn`,
`gamma`), `frequencies`; source: `source` (`rlc-series`, `rlc-parallel`,
`line-with-load`, `constant-vswr`), `r`, `l`, `c`, `freq-start`, `freq-stop`,
`freq-count`; files: `csv`, `delimiter`, `touchstone`, `parameter` (`S11`/`S22`),
`renormalize`; style/markers: `smooth`, `markers`, `marker-every`,
`marker-size`, `marker-shape`, `marker-labels`, `label-color`, `freq-unit`,
`start-marker`, `end-marker`, `direction-arrow`, `gradient`, `color-start`,
`color-end`, `color`, `width`, `dashed`.

CSV rows are `Re,Im[,frequency]` with optional `#` comments; Touchstone supports
`RI`, `MA`, `DB`, `HZ`/`KHZ`/`MHZ`/`GHZ` and reference impedance renormalization.

### `smith-line-move`, `smith-series`, `smith-shunt`

```tson
smith-line-move(from:"Z_L" d:0.152 toward:"generator")
smith-series(from:"P1" x:1.0)          // or component:"L" value:5e-9 freq:1e9
smith-shunt(from:"P2" b:-0.5 color:"#8e24aa")
```

`d` is in wavelengths; `toward` is `generator`/`load`. `smith-series` adds `jx`
to impedance (constant-r arc); `smith-shunt` adds `jb` to admittance
(constant-g arc). Element values use `component:"L"|"C"`, `value` (H/F) and
`freq` (Hz).

## Scenarios

All scenario components share:

| property | default | meaning |
|---|---|---|
| `title`, `subtitle` | — | panel title |
| `panel` | true if width ≥ 460 | side narration panel |
| `panel-width` | 0.36 | fraction of width |
| `panel-bg`, `panel-font-size` | theme / 11 | panel style |
| `animate` | true | live animation |
| `speed` | 1 | clock multiplier |
| `loop` | false | restart at the end |
| `pause-between` | 0.25 | seconds between steps |
| `step` | 0 | show a fixed step (1-based) |
| `progress` | — | fixed progress inside `step` (0..1) |
| `show-badges` | false | numbered markers in animate mode |
| chart properties | — | `z0`, `mode`, `grid`, scales, colours, ... |

Print mode draws all steps in their final state with numbered badges **unless**
`step`/`progress` is set explicitly (useful for static slides and dump
regression at a chosen progress). Live mode derives `(step, progress)` purely
from `pageElapsedSeconds()`. `step` and `progress` therefore give deterministic
dump/print output.

### `smith-single-stub`

Inputs: `z`, `zn`, `y`, `yn` (aliases `z-l`, `zn-l`, `y-l`, `yn-l`),
`stub` (`short`/`open`), `stub-position` (`shunt`/`series`), `solution` (1/2),
`show-both`. Steps: load → (admittance grid for shunt) → rotate to the
`g/r = 1` circle → add the stub → matched. Shows `d`, `b`/`x`, stub length and
final VSWR.

### `smith-double-stub`

Inputs: load, `d1`, `spacing` (or `s`, default 0.125 λ), `stub`, `position`,
`solution`, `fix`. Steps: load → rotate to stub 1 → auxiliary circle → add
`b1` → rotate `s` → add `b2` → matched. When the load falls in the forbidden
region (`g1 > 1/sin²(2πs)`), the region is shaded and reported; `fix:true`
moves `d1` to a feasible value and animates the corrected network.

### `smith-quarter-wave`

Inputs: load, `solution`. Steps: load → rotate to the real axis → show `R` and
`Z_T = √(Z0·R)` → matched.

### `smith-l-match`

Inputs: load, `freq` (Hz), `topology` (e.g. `series-L+shunt-C`), `solution`.
Steps: load → first element (series on constant-r, shunt on constant-g) →
second element → matched. Element values in H/F are shown at `freq`.

### `smith-vswr-demo`

Inputs: load, `d-start`, `d-stop`, `period` (seconds). A moving dot follows the
VSWR circle; `|Γ|` and VSWR stay constant. Print mode shows the full circle and
λ/8 markers.

## Additional components

### Smith-chart layers

```tson
smith-zoom(center:(0,0) radius:0.28 zoom-at:"top-right" zoom-size:0.38)
smith-stability-circles(s11:"0.4+j0.1" s12:"0.05" s21:"2.5" s22:"0.3-j0.2")
smith-gain-circles(s11:"0.2" s21:"2" s22:"0.3" gains:"14,12,10")
smith-noise-circles(fmin:1.2 rn:0.1 gamma-opt:"0.3+j0.1" nf:"1.5,2.0")
smith-load-pull(center:"0.3+j0.1" values:"1,2,3")
smith-q-circle(qs:"1,2,3,5")
```

### Rectangular RF plots

```tson
standing-wave(z-l:"100+j50" d:0.5 mode:"both")
s-parameter-plot(touchstone:"data/antenna.s1p" parameter:"S11" mode:"db")
filter-response(type:"lowpass" response:"butterworth" order:5 f0:2e9)
friis(ptx:20 gtx:6 grx:2 freq:2.4e9 distance-start:1 distance-stop:1000)
radar-range(ptx:60 gtx:30 grx:30 freq:10e9 rcs:1)
tdr(zl:"open" length:0.3 mode:"step")
```

### Schematics / calculators / system

```tson
smith-circuit(kind:"single-stub" d:0.152 l:0.152 stub:"short")
microstrip(w:3 h:1.6 er:4.4)
stripline(w:2 h:1.6 er:4.4)
coax(a:0.5 b:1.65 er:2.1)
filter-layout(type:"lowpass" order:5)
patch-antenna(freq:2.4e9 er:4.4 h:1.6e-3)
link-budget(ptx:20 gtx:6 grx:2 freq:2.4e9 distance:1000)
rf-budget(stages:"LNA,20,1.5;Filter,-3,3;Mixer,-8,9")
bounce-diagram(gamma-s:"0.2" gamma-l:"-0.5")
antenna-3d-pattern(n:8 d-lambda:0.5 steering:20)
antenna-efficiency-gain(length-start:0.2 length-stop:1.2 mode:"gain")
antenna-polarization(axial-ratio:3 tilt:20)
antenna-mutual-coupling(d-start:0.1 d-stop:2)
fresnel-zone(distance:1000 freq:2.4e9 obstruction:4)
ray-tracing-2d(distance:100 tx-height:20 rx-height:2)
directional-coupler(coupling:10 directivity:20 isolation:30)
wilkinson(n:2 z0:50 freq:2.4e9)
hadruwaves-smith(touchstone:"data/export.s1p" parameter:"S11")
```

### Extension points / limitations of the additions

* Gain circles use the standard **unilateral** approximation (S12 = 0); the
  component title says so.
* `antenna-3d-pattern` draws the rotationally symmetric far field as a filled,
  depth-sorted 270° cutaway surface of revolution around the array axis, with a
  small polar-cut inset for the exact lobe shape. It is a teaching visualization,
  not a full spherical measurement renderer.
* `antenna-mutual-coupling` and `antenna-efficiency-gain` are first-order
  analytical models; replace them with a MoM/Touchstone sweep when available.
* `hadruwaves-smith` consumes a Hadruwaves/VNA Touchstone or CSV export; it does
  not start a Hadruwaves runtime.

The dump renderer receives semantic payloads:
`kind:"smith-chart"` (transform, center/radius, named points),
`kind:"smith-layer"` (point/arc/curve/circle data), and
`kind:"smith-scenario"` (steps, current step, progress, key Γ points).
This is what the regression tests assert, independently of the painted pixels.

## Extension points / known limitations

* The geometry registry (`NTxGeometryIndex`) indexes nodes, not arbitrary chart
  points. The chart stores `SmithChartModel.namedPoints` (and exposes it through
  `SmithChartModel`) so a future registry adapter can register the chart circle
  and named points without changing the chart.
* The dipole impedance model in the antennas extension is the classical
  induced-EMF sinusoidal-current model, valid for about 0.3λ–1.2λ; a short-dipole
  approximation is used below 0.3λ. It can be replaced by a MoM/Touchstone sweep.
* Lossy lines are supported by the math (`attenuationNepersPerWavelength`) but
  the chart layers currently draw lossless rotations.
