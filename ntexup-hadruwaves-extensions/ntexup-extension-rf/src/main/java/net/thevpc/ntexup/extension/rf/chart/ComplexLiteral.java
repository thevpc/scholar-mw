package net.thevpc.ntexup.extension.rf.chart;

import net.thevpc.ntexup.extension.rf.math.Complex;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TSON-friendly complex literal parser.
 *
 * <p>Accepted forms (spaces ignored):</p>
 * <pre>
 *   50            -> 50 + j0
 *   50+j25        -> 50 + j25
 *   50 - j25      -> 50 - j25
 *   -j25          -> 0 - j25
 *   j             -> 0 + j1
 *   (50,25)       -> 50 + j25
 *   50&lt;45        -> polar form, angle in degrees
 *   inf           -> infinite real impedance
 * </pre>
 */
public final class ComplexLiteral {

    private static final Pattern RECT = Pattern.compile(
            "^([+-]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)(?:[eE][+-]?\\d+)?)?([+-]?)j([+-]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)(?:[eE][+-]?\\d+)?)?$");

    private ComplexLiteral() {
    }

    public static Complex parse(String text) {
        if (text == null) {
            return null;
        }
        String s = text.trim().replace(" ", "").replace("\u00a0", "");
        if (s.isEmpty()) {
            return null;
        }
        if ("inf".equalsIgnoreCase(s) || "+inf".equalsIgnoreCase(s)
                || "infinity".equalsIgnoreCase(s) || "∞".equals(s)) {
            return Complex.INF;
        }
        if ("-inf".equalsIgnoreCase(s) || "-infinity".equalsIgnoreCase(s)) {
            return new Complex(Double.NEGATIVE_INFINITY, 0);
        }
        if ((s.startsWith("(") && s.endsWith(")")) || (s.startsWith("[") && s.endsWith("]"))) {
            String inner = s.substring(1, s.length() - 1);
            String[] parts = inner.split("[,;]");
            if (parts.length == 2) {
                Double re = parseDouble(parts[0]);
                Double im = parseDouble(parts[1]);
                if (re != null && im != null) {
                    return new Complex(re, im);
                }
            }
            return null;
        }
        int polar = s.indexOf('<');
        if (polar < 0) {
            polar = s.indexOf('∠');
        }
        if (polar > 0) {
            Double mod = parseDouble(s.substring(0, polar));
            Double deg = parseDouble(s.substring(polar + 1));
            if (mod != null && deg != null) {
                return Complex.polar(mod, Math.toRadians(deg));
            }
            return null;
        }
        String norm = s.replace('i', 'j').replace('I', 'j');
        if (norm.indexOf('j') >= 0) {
            Matcher m = RECT.matcher(norm);
            if (!m.matches()) {
                return null;
            }
            String rePart = m.group(1);
            String sign = m.group(2);
            String imPart = m.group(3);
            double re = rePart == null || rePart.isEmpty() ? 0.0 : Double.parseDouble(rePart);
            double im;
            if (imPart == null || imPart.isEmpty()) {
                im = 1.0;
            } else {
                im = Double.parseDouble(imPart);
            }
            if ("-".equals(sign)) {
                im = -im;
            }
            return new Complex(re, im);
        }
        Double re = parseDouble(s);
        return re == null ? null : new Complex(re, 0);
    }

    private static Double parseDouble(String s) {
        try {
            return Double.parseDouble(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Formats a complex number in the same literal syntax (no units). */
    public static String format(Complex c) {
        if (c == null) {
            return "";
        }
        if (c.im() == 0) {
            return fmt(c.re());
        }
        if (c.re() == 0) {
            return (c.im() < 0 ? "-j" : "j") + fmt(Math.abs(c.im()));
        }
        return fmt(c.re()) + (c.im() < 0 ? "-j" : "+j") + fmt(Math.abs(c.im()));
    }

    /** Formats with an explicit unit suffix. */
    public static String format(Complex c, String unit) {
        String s = format(c);
        return unit == null || unit.isEmpty() ? s : s + " " + unit;
    }

    private static String fmt(double v) {
        if (v == Math.rint(v) && Math.abs(v) < 1e15) {
            return String.valueOf((long) v);
        }
        return String.format(java.util.Locale.ROOT, "%.4g", v);
    }
}
