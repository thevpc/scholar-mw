# Correctness audit — defects that can produce wrong results

**Scope:** `hadrumaths` (expression core, `Domain`, evaluation protocol, transforms, serialization)
and the `hadruwaves` call sites that depend on them.
**Out of scope by request:** refactors, API redesign, performance, naming, interface size.

**Method:** static reading of the sources in this tree (every claim cites file and line).
No build, no test run, no runtime experiment. Items marked *latent* cannot be reached
today because an earlier defect throws first; they become live the moment that one is fixed,
so they are ordered accordingly in §3.

**Guiding rule for every fix below:** the smallest change that makes the code return the
value it already claims to return. No new abstractions, no renames, no behaviour "improvements".

---

## 1. Summary

| ID | Severity | Area | Where | What goes wrong |
|----|----------|------|-------|-----------------|
| C1 | **High** | 3-D support | `DomainXYZ.intersect` | Intersecting two 3-D boxes sets the **z** interval to the **y** intersection |
| C2 | **High** | `%` operator | `Reminder` | Union domain + AND evaluation: `a % 0` → `NaN` reported as a *defined* sample |
| C3 | **High** | config / geometry | `util/ExprElementParser` | `"Y"` and `"Z"` parse to `Maths.X` |
| C4 | Medium | transforms | `ExpressionTransformFactory` | Dispatch keyed by `ExpressionTransform.class`, looked up by concrete class → `NoSuchElementException` for every `symmetric` / `translated` / `opposite` / `doubleMul` / `domainMul` call |
| C5 | **Critical (latent)** | transforms | `Mul` static transformer | A product is rewritten as a **sum** |
| C6 | Medium | support arithmetic | `Domain.ofBounds(xmin,xmax,ymin,ymax,zmin,zmax)` | Empty-check compares `zmax` to **`ymin`** |
| C7 | Medium | support arithmetic | `Expressions.domainIntersectHelper` + `Domain.ofBounds` | A disjoint intersection becomes the point `[0,0]` and survives as a zero-width band; a later `expand` resurrects a phantom slab |
| C8 | Medium | support arithmetic | `Domain.expand(xmin,xmax,ymin,ymax)` | The y margin is taken from `xmax` |
| C9 | Medium | serialization | `Mul`, `Plus`, `Div`, `Db`, `Pow`, `Reminder` `toElement()` | Wrong node name / placeholder operands: a saved product reloads as a `Rooftop`, a decibel function as a `Div` |
| C10 | Low | support arithmetic | `Domain._expandPercent` | Lower margin uses `|xmax|` when `xmax = +∞` → `-∞` |
| C11 | Low | `Domain` as a value | `Domain.getType/isZero/toDouble` | Empty domain is "not zero" and converts to the constant `1` |

Verified **not** broken (kept as reference implementations, see §5): `Mul`'s AND evaluation,
`Minus`'s OR evaluation, the batch evaluators' per-sample marker reset, `Expr.cast`'s fail-fast
type coercion.

---

## 2. Findings

### C1 — `DomainXYZ.intersect` returns the y-interval as the z-interval

**Where:** `hadrumaths/hadrumaths/src/main/java/net/thevpc/scholar/hadrumaths/DomainXYZ.java:261-274`

```java
case 3: {
    Expressions.domainIntersectHelper(xmin, xmax, other.xmin(), other.xmax(), minMax);
    double xmin = minMax[0];  double xmax = minMax[1];  int xu = (int) minMax[2];
    Expressions.domainIntersectHelper(ymin, ymax, other.ymin(), other.ymax(), minMax);
    double ymin = minMax[0];  double ymax = minMax[1];  int yu = (int) minMax[2];
    Expressions.domainIntersectHelper(ymin, ymax, other.ymin(), other.ymax(), minMax); // redundant
    if (xu == yu && xu==minMax[2] && xu == 1) { return this; }
    return Domain.ofBounds(xmin,xmax,ymin, ymax, minMax[0], minMax[1]);   // <-- z = y
}
```

**Symptom:** `zmin/zmax` are never intersected. `minMax[0..1]` at the `return` still hold the
**y** intersection (the third helper call recomputes the same y interval, it does not touch z).
Any 3-D intersection where y and z intervals differ produces a box with the wrong z extent.

**Trigger:** any `DomainXYZ.intersect(...)` with both operands 3-D. `Mul`, `Div`, `Pow` and
`Domain.range(...)` all call `intersect`.

**Minimal fix:** intersect z, once, and drop the duplicated y call:

```java
Expressions.domainIntersectHelper(ymin, ymax, other.ymin(), other.ymax(), minMax);
double ymin = minMax[0], ymax = minMax[1];
int yu = (int) minMax[2];
Expressions.domainIntersectHelper(zmin, zmax, other.zmin(), other.zmax(), minMax);
double zmin = minMax[0], zmax = minMax[1];
int zu = (int) minMax[2];
if (xu == 1 && yu == 1 && zu == 1) { return this; }
return Domain.ofBounds(xmin, xmax, ymin, ymax, zmin, zmax);
```

**Regression test:**
`Domain.ofBounds(0,1, 0,1, 2,3).intersect(Domain.ofBounds(0,1, 0,1, 0,5))`
must yield `zmin=2, zmax=3` (today: `zmin=0, zmax=1`).

**Risk:** none. Pure arithmetic correction; no shape/type implications.

---

### C2 — `Reminder` mixes a union domain with AND evaluation

**Where:** `symbolic/polymorph/num/Reminder.java:41-43` (domain) and `:285-299` (class inherits
`DoubleToDoubleDefaults.DoubleToDoubleBinaryDDDD`).

```java
protected Reminder(Expr first, Expr second) {
    this.expressions = new Expr[]{first, second};
    _domain = first.getDomain().expand(second.getDomain());   // union
}
```

`DoubleToDoubleBinaryDDDD` (`symbolic/DoubleToDoubleDefaults.java:475-533`) evaluates the right
child with a marker that is still `true` from the left child:

```java
BooleanRef defined2 = BooleanMarker.ref();
double a = c1.evalDouble(x, y, z, defined2);
if (defined2.get()) {
    double b = c2.evalDouble(x, y, z, defined2);   // never reset
    if (defined2.get()) { defined.set(); return evalDoubleSimple(a, b); }
}
```

**Symptom:** the union domain says "defined if either operand is defined", so the gate
`contains(x)` passes when only the dividend is defined. The template then sees
`defined2 == true` (from `c1`), takes `b == 0`, and returns `a % 0` = **`NaN`** as a
*defined* sample. The batch evaluator writes that `NaN` into the result array and marks the
cell as defined.

**Same template, `Div` and `Pow`:** their domains are `intersect`, so the `contains` gate masks
the defect in the common case. It still leaks when a child is undefined *inside* its own static
domain — a custom function whose body is singular, or a nested `Div`. Then `a / 0` = `±Infinity`
or `a ^ 0` = `1` is reported as a valid value.

**Minimal fix (two independent parts, both needed):**

1. Template — two markers, no reuse (`symbolic/DoubleToDoubleDefaults.java:475-533`, all three
   overloads):

```java
BooleanRef d1 = BooleanMarker.ref();
double a = c1.evalDouble(x, y, z, d1);
if (!d1.get()) { return 0; }
BooleanRef d2 = BooleanMarker.ref();
double b = c2.evalDouble(x, y, z, d2);
if (!d2.get()) { return 0; }
defined.set();
return evalDoubleSimple(a, b);
```

2. `Reminder` — the divisor's support is a precondition, not a union:

```java
_domain = first.getDomain().intersect(second.getDomain());
```

**Regression test:**
`f = x % y` with `y` supported on `[0,1]` and `x` on `[-1,1]`.
At `x = 2` the sample must be **undefined** (batch cell not marked defined), not `NaN` and not
"defined". For `Div`: `(1/x) / (1/x)` at `x = 0` must not produce `Infinity` as a defined value.

**Risk:** low. Changing `Reminder`'s domain to `intersect` narrows its support, which is what
`a % 0` being undefined means. If any caller relied on the union to keep a term alive outside the
divisor's support, that caller was already getting `NaN`.

---

### C3 — `ExprElementParser` maps `Y` and `Z` to `Maths.X`

**Where:** `hadrumaths/hadrumaths/src/main/java/net/thevpc/scholar/hadrumaths/util/ExprElementParser.java:40-49`

```java
case "X": case "x": return NOptional.of(Maths.X);
case "Y": case "y": return NOptional.of(Maths.X);   // <-- X
case "Z": case "z": return NOptional.of(Maths.X);   // <-- X
```

**Symptom:** any expression loaded from `NElement`/JSON that refers to `y` or `z` silently becomes
an `x` function. `Maths.Y` and `Maths.Z` exist (`Maths.java:79-80`) and are simply never produced.
This is the entry point for the declarative project model (Studio, `ntexup-*`), so a saved 2-D/3-D
problem reloads as a 1-D one — wrong numbers, no error.

**Minimal fix:**

```java
case "Y": case "y": return NOptional.of(Maths.Y);
case "Z": case "z": return NOptional.of(Maths.Z);
```

**Regression test:** parse `NElement.ofName("y")` and `("z")`; assert `equals(Maths.Y)` /
`equals(Maths.Z)` and `evalDouble(0,3,0) == 3`.

**Risk:** none — unless some persisted file was produced *by* this parser and therefore contains
`X` where `Y` was meant; that data is already wrong and cannot be distinguished.

---

### C4 — Transform dispatch looks up the concrete class, registration uses the base class

**Where:** `ExpressionTransformFactory.java:22-51`

```java
setExpressionTransformer(Mul.class, ExpressionTransform.class, ...);   // key = base class
...
public static <T extends Expr> T transform(Expr e, ExpressionTransform transform) {
    return (T) getExpressionTransformer(e.getClass(), transform.getClass()).transform(e, transform);
}
```

`getExpressionTransformer` walks the *expression* hierarchy, then does `map.get(transformerClass)`.
Every production registration uses `ExpressionTransform.class`; every helper builds a subclass:

| helper | transform class | registered? |
|---|---|---|
| `doubleMul(d)` | `DoubleMultiplierTransform` | no |
| `domainMul(d)` | `DomainXYMultiplierTransform` | no |
| `opposite(axis)` | `OppositeTransform` | no |
| `symmetric(axis,d)` | `SymmetryTransform` | no |
| `translate(x,y)` | `TranslateTransform` | no |

**Symptom:** `Expressions.symmetric/opposite/translated/xtranslated/ytranslated/crossDomainXY` and
`ExpressionTransformFactory.transform(e, <subclass>)` throw
`NoSuchElementException("Missing class ... for class ...")`.
Live call sites: `hadruwaves/.../mom/project/series/CSerieSymmetricXY.java:26-27` and
`hadruwaves/.../mom/testfunctions/gpmesh/GpAdaptiveMultiMesh.java:107` (`EACH_X_SYMMETRY`),
`:116` (`EACH_Y_SYMMETRY`), `:133-134` (`SUM_X_SYMMETRY`, via `xtranslated` + `symmetric`).

This is a crash, not a wrong number — but it is a correctness hole in the same area as C5, and
fixing it *without* fixing C5 converts the crash into silently wrong values. Keep them together.

**Minimal fix (dispatch only):** fall back to the base-class entry:

```java
public static <T extends Expr> T transform(Expr e, ExpressionTransform transform) {
    for (Map<Class, ExpressionTransformer> m : expressionToExpressionTransformers.findMatches(e.getClass())) {
        ExpressionTransformer t = m.get(transform.getClass());
        if (t == null) { t = m.get(ExpressionTransform.class); }
        if (t != null) { return (T) t.transform(e, transform); }
    }
    throw new NoSuchElementException("Missing " + transform.getClass() + " for " + e.getClass());
}
```

**But note:** none of the registered handlers *applies* the transform payload. `Mul`'s handler
recurse into children and returns a combination, ignoring `DomainXYMultiplierTransform.value`;
the same is true for `Plus`, `Div`, `Pow`, `Minus`, `Reminder`, `Neg`, `Any` and the `Ref*`
classes. So the fallback above makes `Expressions.symmetric(...)` return the input **unchanged**
(a mirrored mesh cell stays where it was) instead of throwing. That is a silent wrong answer.

**Therefore the correct minimal change is:** implement the payload for the two transforms that
have live callers, and make the rest fail loudly:

- `DomainXYMultiplierTransform` → `expr.mul(transform.getValue())` (for `Mul`: `Maths.prod(children).mul(domain)`);
- `SymmetryTransform` → mirror the domain and the inner function about `axis` within `value`
  (this needs the same domain-mirroring arithmetic the old `FunctionFactory` code used);
- `DoubleMultiplierTransform`, `TranslateTransform`, `OppositeTransform` → `throw new
  UnsupportedOperationException(...)` until implemented, so no caller gets a silent identity.

**Regression test:** `Expressions.symmetric(CosXCosY.of(...) on [0,1]×[0,1], Axis.X, [0,2]×[0,1])`
must have support `[1,2]×[0,1]`; `Expressions.crossDomainXY(X, [0,1])` must equal `X` restricted to
`[0,1]`, i.e. `getDomain()` = `[0,1]`.

**Risk:** medium — the symmetry payload is the only item here that needs domain arithmetic rather
than a one-line correction.

---

### C5 — `Mul`'s transform rewrites a product as a sum (latent, critical)

**Where:** `symbolic/polymorph/num/Mul.java:31-43`

```java
ExpressionTransformFactory.setExpressionTransformer(Mul.class, ExpressionTransform.class,
    new ExpressionTransformer() {
        public Expr transform(Expr expression, ExpressionTransform transform) {
            Mul e = (Mul) expression;
            Expr[] e2 = new Expr[e.expressions.size()];
            for (int i = 0; i < e2.length; i++) {
                e2[i] = ExpressionTransformFactory.transform(e.expressions.get(i), transform);
            }
            return Maths.sum(e.expressions.toArray(new Expr[0]));   // <-- sum
        }
    });
```

**Symptom:** every `Mul` passed through this transformer becomes a `Plus`. Compare the siblings,
which all reconstruct with their own factory (`Div.of`, `Pow.of`, `Minus.of`, `Reminder.of`,
`Plus.of`). The handler also ignores `transform` entirely (no domain multiplication), so it is
wrong twice: wrong operator, no payload.

**Reachability:** today the only callers pass `domainMul(...)`, which throws first (C4). Once C4
is fixed, the legacy Zs path
`hadruwaves/.../str/zsfractalmodel/ZsFactalMatrixAWaveguideSerialEvaluator.java:64,133`
would compute scalar products of **sums** instead of products — a silently wrong impedance matrix.

**Minimal fix:** reconstruct the product and apply the payload:

```java
Expr[] e2 = new Expr[e.expressions.size()];
for (int i = 0; i < e2.length; i++) {
    e2[i] = ExpressionTransformFactory.transform(e.expressions.get(i), transform);
}
return Maths.prod(e2);
```

**Regression test:** `ExpressionTransformFactory.transform(Mul.of(2, X), domainMul([0,1]))`
must equal `2*X` restricted to `[0,1]` (same `getDomain()`, `evalDouble(0.5) == 1.0`), and must
**not** be a `Plus`.

**Risk:** none once C4's dispatch is in place; the two must be committed together.

---

### C6 — 3-D `ofBounds` empty-check compares `zmax` to `ymin`

**Where:** `Domain.java:277`

```java
} else if ((xmin == 0 && xmax <= xmin) && (ymin == 0 && ymax <= ymin) && (zmin == 0 && zmax <= ymin)) {
    return EMPTYXYZ;
```

**Symptom:** `EMPTYXYZ` is returned only when `zmax <= ymin`, which is unrelated to z's emptiness.
An all-degenerate `ofBounds(0,0, 0,0, 0,0)` returns a `DomainXYZ(0,0,0,0,0,0)` instead of the
canonical `EMPTYXYZ`; `isEmpty()` still reports true, but identity/equality and every
`instanceof EMPTY*` shortcut miss.

**Minimal fix:** `zmax <= zmin`.

**Regression test:** `Domain.ofBounds(0,0,0,0,0,0) == Domain.EMPTYXYZ` (identity, not just `isEmpty`).

**Risk:** none.

---

### C7 — Disjoint intersection becomes a zero-width band at the origin

**Where:** `Expressions.domainIntersectHelper` (`Expressions.java:320-334`) writes `[0,0]` for an
empty intersection; `Domain.ofBounds(...)` only canonicalises to `EMPTYXY`/`EMPTYXYZ` when **every**
axis is the zero-degenerate point (`Domain.java:260`, `:277`).

```java
if (b < c) {          // disjoint
    minMax[0] = 0;
    minMax[1] = 0;
    minMax[2] = 0;
}
```

**Symptom:** `[0,1]×[0,1] ∩ [2,3]×[0,1]` becomes `DomainXY(0, 0, 0, 1)`, not `EMPTYXY`.
`contains` rejects every point (half-open `x >= xmin && x < xmax`), so pointwise values stay `0`
— but:

- `getDomain()` reports bounds at the **origin** that were never in either operand;
- any later union (`Plus`'s `expand`, `Domain.expand`) turns the zero-width band into a real slab
  `[0, 3]`, so the composite support now covers a region neither operand had;
- `Domain.range(...)` for that composite samples the extra slab, and so does any caller that
  derives its sampling window from `getDomain()` (plots, `Boundary`/`MomStructure` validation).
  Pointwise values stay correct because each node still gates on its own `contains`.

The same relocation happens in the base `Domain.intersect` (`Domain.java:109-112`), which snaps
`x1 = x2 = 0.0D` when `|x1 - x2| < 1e-12`. All three concrete subclasses override `intersect`, so
that copy is currently dead code — fix or delete it, but do not leave it as a template.

**Minimal fix (two lines of normalisation, no algorithmic change):**

```java
// Expressions.domainIntersectHelper: keep the coordinate, let ofBounds decide emptiness
minMax[0] = c;  minMax[1] = c;  minMax[2] = 0;

// Domain.ofBounds(xmin,xmax,ymin,ymax): any degenerate axis means empty
} else if (xmax <= xmin || ymax <= ymin) {
    return EMPTYXY;
```
and the analogous `|| zmax <= zmin` for the 3-D overload.

**Regression test:** `a = [0,1]×[0,1]`, `b = [2,3]×[0,1]`:
`a.intersect(b)` must be `EMPTYXY`, and `a.intersect(b).expand([10,20]×[0,1])` must equal
`[10,20]×[0,1]` (today it is `[0,20]×[0,1]`).

**Risk:** low. A zero-width domain is already empty under `contains`, so canonicalising it changes
no value — only the reported support. Check that nothing intentionally builds a zero-width domain
as a "point source": `Domain.ofBounds(0,0)` already returns `EMPTYX` today, so that pattern is
already impossible.

---

### C8 — `Domain.expand(xmin,xmax,ymin,ymax)` passes `xmax` as the y margin

**Where:** `Domain.java:894-896`

```java
public Domain expand(double xmin, double xmax, double ymin, double ymax) {
    return expand(xmin, xmax, ymin, xmax, 0, 0);   // ymax -> xmax
}
```

**Symptom:** the y margins are `ymin` (lower) and **`xmax`** (upper) instead of `ymax`. With
`expand(0.1, 0.2, 0.3, 0.4)` a `[0,1]²` domain becomes `[-0.1,1.2]×[-0.3,1.2]` instead of
`[-0.1,1.2]×[-0.3,1.4]`. Padding is asymmetric and silently depends on the x margin.

**Minimal fix:** `return expand(xmin, xmax, ymin, ymax, 0, 0);`

**Regression test:** the example above, asserting both axes.

**Risk:** none. No internal caller was found in this tree, so the blast radius is external callers —
which is exactly why it should be fixed before someone uses it.

---

### C9 — `toElement()` emits wrong node names and placeholder operands

**Where (verified, all in `symbolic/polymorph/`):**

| Node | Emitted | Line |
|---|---|---|
| `MulDoubleToComplex` | `ofNamedObject("Rooftop")` | `num/Mul.java:350` |
| `MulDoubleToVector` | `ofNamedObject("Rooftop")` | `num/Mul.java:440` |
| `MulDoubleToMatrix` | `ofNamedObject("Rooftop")` | `num/Mul.java:617` |
| `MulDoubleToDouble` | `ofNamedObject("Mul")`, no children | `num/Mul.java:258` |
| `PlusDoubleTo*` (all 4) | `ofNamedObject("Plus", ofName("a"), ofName("b"))` | `num/Plus.java:276,347,371,447` |
| `DivDoubleTo*` (all 10) | `ofNamedObject("Div", ofName("double"), ofName("double"))` etc. | `num/Div.java:306-449` |
| `PowDoubleTo*` (all 10) | `ofNamedObject("Pow")` | `num/Pow.java:270-418` |
| `Reminder*` (all 5) | `ofNamedObject("Reminder")` | `num/Reminder.java:292-375` |
| `Db*` (all 4) | `ofNamedObject("Div")` | `trigo/Db.java:117-165` |

`util/ExprElementParser` handles only a fixed set of unary names (`sin`, `cos`, …), binary
operators, names and tuples — it has no `mul`/`plus`/`div`/`pow` case, and `Rooftop` is not
handled either. So a round-trip through `toElement()` / `parse(...)` cannot reproduce these nodes:
it yields a parse error today, and would yield a *different* expression the moment someone adds
those names (e.g. `Div("double","double")` → `param("double") / param("double")`).

**Symptom:** anything that persists an expression — the Studio project model, `ntexup-*`
extensions, JSON fixtures — either fails to reload or reloads a different expression, i.e. a
different numerical problem.

**Minimal fix (per node, no new model):** emit the real structure, mirroring the nodes that already
do it correctly (`DomainExpr.toElement`, `Rooftop` itself):

```java
// MulDoubleToDouble
return NElement.ofNamedObject("Mul", /* children as elements */);
// DbDoubleToDouble
return NElement.ofNamedObject("Db", childElement);
```
and add the matching cases to `ExprElementParser` (`"mul"`, `"plus"`, `"div"`, `"pow"`,
`"reminder"`, `"db"`, `"rooftop"`).

**Regression test (the property that matters):** for a set of expressions covering every node
type, `ExprElementParser.parse(e.toElement()).get().equals(e)` and
`evalDouble` agreement at three sample points.

**Risk:** low for the emitters; the parser additions are mechanical. The full `NElement` schema is
a separate, larger topic (see §6).

---

### C10 — `_expandPercent` uses the wrong endpoint for the lower margin

**Where:** `Domain.java:898-926`

```java
if (xmax == Double.POSITIVE_INFINITY) {
    return new double[]{xmin - Math.abs(xmax) * percent, xmax};   // |xmax| = Infinity
}
```

**Symptom:** for a half-unbounded interval the lower bound becomes `-Infinity` instead of
`xmin - |xmin| * percent`, i.e. the domain silently becomes fully unbounded.
`Domain.expandPercent` is used by `MomStructure` (`:1125`, `:1345`) and `DefaultHWcene` (`:56`),
currently on bounded domains, so this is latent rather than active.

**Minimal fix:** `xmin - Math.abs(xmin) * percent`.

**Regression test:** `Domain.ofBounds(1, +INF).expandPercent(0.5f)` → `xmin == 0.5`.

**Risk:** none.

---

### C11 — `Domain` as a value: empty domain is not zero, and converts to `1`

**Where:** `Domain.java:1977-1979` (`getType`), `:2008-2010` (`isZero`), `:2499-2511`
(`evalDoubleSimple`).

```java
public ExprType getType() { return isUnbounded1() ? ExprType.DOUBLE_NBR : ExprType.DOUBLE_EXPR; }
public boolean isZero() { return false; }
public double evalDoubleSimple(double x) { return 1; }
```

**Symptom:** three consequences, all on the "domain used as an indicator function" path:

- `EMPTYX.isZero()` is `false`, so `ExprDefaults.isZeroAny(...)` never prunes a factor whose domain
  is empty (cost, and a `0 * domain` product that survives simplification);
- `evalDoubleSimple` returns `1` regardless of the point — safe only because every `evalDouble`
  overload gates on `contains`, but any caller that invokes `evalDoubleSimple` directly gets the
  indicator of the whole space;
- `toDouble()` on `EMPTYX` therefore yields `1`, not `0`, and `getType()` claims
  `DOUBLE_NBR` for `FULLX` (correct: the indicator is the constant 1) but also for any
  half-unbounded domain, where it is not constant.

**Minimal fix:** `isZero()` → `return isEmpty();` and `toDouble()` → `return isEmpty() ? 0 : 1;`
(or throw for bounded non-constant domains). Leave `evalDoubleSimple` alone; it is only reachable
behind `contains`.

**Regression test:** `Domain.EMPTYX.isZero()` is `true`; `((Expr) Domain.EMPTYX).toDouble() == 0`;
`Domain.ofBounds(0,1).toDouble()` is `1` only if you decide bounded indicators are constants
(otherwise it should throw — pick one and document it in the test name).

**Risk:** low, but this one is a semantic decision, not a typo. If anything depends on
`Domain.isZero() == false` (e.g. code that uses `!isZero()` to mean "has a support"), change that
call site first.

---

## 3. Fix order

Dependencies are real; the order below is the one that never leaves the tree in a worse state.

**Phase 0 — harness (before any fix).**
Add the regression tests of §2 as failing tests. They are all tiny and need no fixtures except
`Domain` arithmetic and `evalDouble` on two or three nodes.

**Phase 1 — support arithmetic (no dependency on anything else).**
`C1` → `C6` → `C8` → `C10` → `C7`.
All are local arithmetic; each is independently revertible.

**Phase 2 — evaluation protocol.**
`C2` (template two-marker fix, then `Reminder` domain).
`C2`'s template fix also removes the last reason for `Minus`'s override to exist — leave the
override in place (it is correct and self-documenting), just note it in the commit message.

**Phase 3 — transforms, as one commit.**
`C4` + `C5` together, `C5` first inside the commit:
1. `Mul` returns `Maths.prod` and applies the payload;
2. dispatch falls back to `ExpressionTransform.class`;
3. unimplemented payloads (`DoubleMultiplierTransform`, `TranslateTransform`, `OppositeTransform`)
   throw instead of returning the input;
4. implement `DomainXYMultiplierTransform` and `SymmetryTransform` (the two with live callers).
Do **not** ship step 2 without step 1.

**Phase 4 — serialization and parsing.**
`C3` (one-line), then `C9` (emitters + parser cases), then the round-trip property test.

**Phase 5 — semantics of `Domain` as a value.**
`C11`, with the call-site audit described above.

---

## 4. Verification

- **Unit level:** every item in §2 has a test that asserts a *value*, not a type: domain bounds,
  `evalDouble` results, `getDomain()` equality, and `parse(toElement(e)).equals(e)`.
  Suggested home: `hadrumaths/hadrumaths/src/test/java/net/thevpc/scholar/hadrumaths/test/core/`
  (next to `ExprTest`, `ComplexTest`).
- **Module level:** `mvn -f hadrumaths/pom.xml -pl hadrumaths -am test`.
  The module already has JUnit tests there; do not add a new framework.
- **Integration level (after Phase 3):** the live symmetry call sites — `CSerieSymmetricXY` and
  the `EACH_*_SYMMETRY` / `SUM_*_SYMMETRY` modes of `GpAdaptiveMultiMesh` — must run without
  `NoSuchElementException` and produce mirrored supports. The legacy Zs path
  (`hintUseOldZsStyle`) must produce the same matrix as the non-legacy path on a small problem;
  that comparison is the real acceptance test for C4+C5.
- **What this document cannot tell you:** which of these paths are exercised by your current
  studies. Every item above is reachable from public API, but only C1/C2/C3/C6/C7/C9 have call
  sites I could point at inside this tree.

---

## 5. Checked and found correct (do not "fix" these)

These came up during the audit and are the reference implementations for the fixes above.

- **`MulDoubleToDouble.evalDouble`** (`num/Mul.java:262-320`): private `BooleanRef`, checked after
  every operand, `reset()` between operands — AND semantics done right. Keep as the template.
- **`MinusDoubleToDouble.evalDouble`** (`num/Minus.java:329-373`): two independent markers,
  `defined1 || defined2`, with the rule written in a comment (`x - <undefined> = x`). This is the
  model for `Plus`-like operators.
- **`PlusDoubleToDouble.evalDouble`** (`num/Plus.java:250-270`): hands the caller's marker to each
  child and never inspects it — correct OR accumulation, no allocation.
- **Batch evaluators** (`symbolic/DoubleToDoubleDefaults.java:22-110`): `wasSet.set(false)` before
  every sample, `d.set(...)` only when defined. No leakage between samples.
- **`Expr.cast` / `narrow`** (`Expr.java:76-83`, `symbolic/ExprDefaults.java:1197-1203`): a
  non-narrowable coercion throws `ExprNarrowException` instead of dropping the imaginary part.
  Keep that; a silent `complex -> double` would be far worse than the exception.
- **`Range` bounds** (`MathsArrays.rangeCO`, `Domain.range`): half-open on both ends, matching
  `DomainX/DomainXY.contains` (`x >= xmin && x < xmax`). Consistent; do not "close" the interval
  without changing `contains` too.

---

## 6. Deliberately out of scope

- **Refactors** of any kind: the class-per-operation family, the `Expr` interface size, `Maths`
  splitting, the type lattice, `Any` as a tree node.
- **Performance**: the batch evaluators, caching, `Range` computation.
- **The `NElement` schema** beyond making existing emitters round-trip (C9). A canonical
  serialization format is a design task, not a bug fix.
- **`hadrumaths-units`** (parallel hierarchy, not `Expr`) and the plotting layer.
- **Anything requiring a runtime measurement** — no profile, no benchmark, no "this is slow".

---

## 7. Status after verification — applied in `scholar-mw-dcim`

Each finding was re-checked against the sources of `scholar-mw-dcim` before touching anything
(the two checkouts are otherwise the same, except my earlier `Complex*` work; the fixes below
are **not** applied to `scholar-mw`).

| ID | Verdict | Action taken |
|----|---------|--------------|
| C1 | correct | `DomainXYZ.intersect` now intersects **z** (and the early `return this` requires x, y *and* z contained). |
| C2 | correct | `DoubleToDoubleBinaryDDDD` uses **two independent markers** (all 3 overloads); `Reminder`'s domain is now `intersect`, not `expand`. |
| C3 | correct | `ExprElementParser` maps `Y`/`Z` to `Maths.Y`/`Maths.Z`. |
| C4 | correct | **Fixed.** `transform()` is now a structure pass (`transformStructure`, used by all node handlers for recursion) followed by exactly one payload application. Dispatch falls back to the `ExpressionTransform.class` registration. Payloads: `domainMul` → `e.mul(d)`, `doubleMul` → `e.mul(value)` (root); `translate` / `symmetric` / `opposite` are geometric and applied leaf-by-leaf (coordinate leaves are substituted, shape leaves use their own `translate` / `getSymmetricX(Y)`, coordinate-invariant leaves have their support relocated). Unsupported leaves now throw `UnsupportedOperationException` instead of returning a silent identity. Covered by `TransformTest` (11 cases) on coordinate/shape/constant/composite/vector leaves. |
| C5 | correct | `Mul`'s transformer returns `Maths.prod(e2)` (the transformed children, not the originals). Now **reachable and verified** end-to-end: `crossDomainXY(Mul.of(2,X), [0,1])` stays a `Mul`, `2x` at `x=0.5`, zero outside. |
| C6 | correct | `ofBounds(...,zmin,zmax)` compares `zmax <= zmin`. |
| C7 | correct | `ofBounds` (2-D and 3-D) returns `EMPTY*` when **any** axis is degenerate; disjoint intersections are therefore canonical empties rather than a zero-width band at the origin. |
| C8 | correct | `expand(xmin,xmax,ymin,ymax)` passes `ymax`, not `xmax`. |
| C9 | correct in part | The **names** are fixed (`Mul` no longer emits `"Rooftop"`, `Db` no longer emits `"Div"`). Full round-trip is *not* implemented: the parser has no `mul/plus/div/pow/reminder/db` cases, and leaves still emit name-only stubs (`XX`, `Domain`, …), so `parse(toElement(e))` still cannot reproduce a tree. That needs the schema decision this document already lists as out of scope. |
| C10 | correct | `_expandPercent` uses `|xmin|` for the lower margin. |
| C11 | correct in part | `isZero()` → `isEmpty()` and `toDouble()` → `isEmpty() ? 0 : 1`. The `getType()` part of the finding is **inaccurate**: `isUnbounded1()` is true only for a fully unbounded 1-D domain, so `DOUBLE_NBR` is not claimed for half-unbounded domains. `getType()` was left alone. |

### Corrections to this document

- §5 "`Range` bounds (`rangeCO`) … half-open on both ends": inaccurate. `rangeCO` is
  **closed-min / open-max** (as its name and javadoc say); `rangeCC` is the closed variant.
  The advice (do not close it without changing `contains`) is right, and was followed: a change
  that made domains closed was reverted, and sampling was fixed instead.
- C2's note that `Div`/`Pow` "still leak" through the stale marker: their domains are already
  `intersect`, so the leak requires a child that is undefined *inside* its own static domain.
  The template is fixed anyway (it is the right fix for all three users), but the severity is lower
  than stated.
- C4: the claim that the listed call sites are "live" is right, but note that `isXSymmetric`
  (used by `BoxModeFunctions` for mode properties) is only reached when
  `enableDefaultFunctionProperties` is set; `GpAdaptiveMultiMesh`'s `*_SYMMETRY` modes and
  `CSerieSymmetricXY` call it unconditionally when selected.

### Additional calculation defects found while verifying (not in the document)

All confirmed by tests, all fixed:

- `Domain.replaceYmin(newValue)` (2-D case) passed `xwidth()` where `xmax()` belongs, so
  `replaceYmin` silently changed the x extent.
- `MemRawD1ComplexMatrix`:
  - `mul(Complex)` **and** `div(Complex)` wrote `mc.getReal()` into the imaginary array;
  - `absdbls()`, `abs()`, `abssqr()`, `condHadamard()` read `_getr` twice (imaginary part = real part);
  - `maxAbs()` / `minAbs()` returned the **squared** modulus (siblings return the modulus);
  - `coMatrix()` cast the matrix-factory result to `MemRawD1ComplexMatrix` → `ClassCastException`
    with the default factory.
- (Earlier in the same session, from the same family) `MemRawD1ComplexMatrix.norm1()` /
  `normInf()` ignored the row index; `AbstractMatrix.subMatrix` / `AbstractComplexMatrix.subMatrix`
  copied the whole source matrix into an offset of the smaller target (always threw).
- `DefaultDoubleToVector.compose` rebuilt the vector from `updated[0]` **twice**, dropping every
  other component and forcing a 2-D result (hit by symmetry/translation of vector test functions).
- `MemRawD1ComplexMatrix.mul(Complex)` / `div(Complex)` wrote the real part into the imaginary
  array; `absdbls`/`abs`/`abssqr`/`condHadamard` read `_getr` twice; `maxAbs`/`minAbs` returned
  the squared modulus; `coMatrix` cast the factory result.


### Second pass: calculus, simplification, integration (found by the new property tests)

All confirmed by tests and fixed in `scholar-mw-dcim`:

- **`InvSimplifyRule`** rebuilt `inv(x)` as **`-x`** whenever the child had been rewritten
  (`Neg.of(value)` where `Inv.of(value)` belongs). Value-changing:
  `1/(y^2+1) - 1` simplified to `-2.81` instead of `-0.4475`.
- **`PlusSimplifyRule`** emitted a `Complex` for a real constant, so `simplify()` silently
  upgraded every real expression to `DOUBLE_COMPLEX` (and `toDD()` then failed); it also
  compared multipliers with `equals(Complex.ONE)`, which is false for `DoubleExpr(1)`, leaving
  a spurious `1*` factor that later made the product simplifier **drop a denominator**
  (0.02075 → -0.03756 in the repro). Fixed both (real-aware constant, numeric "is one").
- **`NumericIntegrationOperator`**: the `Plus` branch integrated each term with
  `evalDD(child)` — **without the requested domain** — so any term with an unbounded own domain
  (e.g. `X`) was integrated over the whole plane → `NaN`. Now passes `domain`.
- **`AbstractIntegrationOperator.eval`**: rejected the constant types (`DOUBLE_NBR`,
  `COMPLEX_NBR`, `*_EXPR`) with "Unsupported <expr>"; integrating a constant on a domain threw.
- **Differentiators** (all were wrong or missing, some only reachable after the `sqr` fix):
  - `SqrDifferentiator`: `2 * d/dx(f) * f` (self-recursion) → `2·g·g'`;
  - `SinhDifferentiator`: `d/dx(f) * cosh(f)` (self-recursion) → `cosh(g)·g'`;
  - `CosXCosYDifferentiator`: sign flipped on both axes (`+amp·a` with `b-π/2` instead of
    `-amp·a`), so `d/dx 2cos(x)` came out as `+2sin(x)`;
  - `InvDifferentiator`: hard-coded `Axis.X` instead of the requested axis;
  - `AxisFunctionDifferentiator` / `DoubleValueDifferentiator`: returned `Complex` constants
    for real functions → `toDD()` failed on the derivative;
  - **no differentiator for `Linear`**, although `simplify()` rewrites real polynomials as
    `Linear` — every such derivative threw "FunctionDifferentiator for type Linear";
  - `PowDifferentiator`: kept the `f^g` log form for constant exponents, which is `0·∞` at
    `f=0` (`d/dx x^2` was `NaN` at 0); constant exponents now use `g·f^(g-1)·f'`.
- **`Maths.derive`** now guarantees a real-typed derivative for a real input (narrows a
  complex-typed result whose imaginary part is identically zero), so `toDD()` always works.
- **`DefaultDoubleToVector.compose`** rebuilt the vector from `updated[0]` twice (dropping
  components), which broke symmetry/translation of vector test functions.

New tests (all green): `SerializationTest`, `StorageConsistencyTest`, `CalculusTest`,
`SimplifyAndParamTest`, `RandomExprPropertyTest` (40 generated expressions × simplify /
serialize / differentiate), on top of the earlier suites. Module total: **185 tests**.

### Known remaining gaps (not bugs of this list)

- `symmetric`/`opposite` work for `XX/YY/ZZ`, constants, `CosXCosY`, `Shape2D`, `PieceXFunction`
  and composites thereof. Shape leaves without their own `getSymmetricX/Y` (e.g. `Linear`,
  `CosXPlusY`) throw a clear `UnsupportedOperationException`; adding those two implementations is
  a small follow-up if symmetry is needed on linear/`cos(x+y)` test functions.

### Tests

`hadrumaths/hadrumaths/src/test/java/.../test/core/AuditFindingsTest.java` (11 assertions on
C1,C2,C3,C6,C7,C8,C10,C11, the `replaceYmin` defect, and the C9 names), plus
`hadrumaths/.../MemRawD1MatrixTest.java` (9) and `MemRawD1NormTest.java` (5) for the flat-storage
matrix. Module total: **147 tests, all green**; `hadruwaves` compiles against the result.
