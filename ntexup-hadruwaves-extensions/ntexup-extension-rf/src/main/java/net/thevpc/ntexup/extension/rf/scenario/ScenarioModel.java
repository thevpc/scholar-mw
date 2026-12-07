package net.thevpc.ntexup.extension.rf.scenario;

import net.thevpc.ntexup.extension.rf.math.Complex;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Ordered narration + drawable items of a matching scenario. */
public final class ScenarioModel {

    public final String kind;
    public String title = "";
    public String subtitle = "";
    public final List<ScenarioStep> steps = new ArrayList<>();
    public final List<ScenarioItem> items = new ArrayList<>();
    public final List<String> footer = new ArrayList<>();
    public final Map<String, Complex> keyPoints = new LinkedHashMap<>();
    public boolean loopByDefault = false;
    public boolean animateByDefault = true;

    public ScenarioModel(String kind) {
        this.kind = kind;
    }

    public ScenarioModel title(String title) {
        this.title = title == null ? "" : title;
        return this;
    }

    public ScenarioModel subtitle(String subtitle) {
        this.subtitle = subtitle == null ? "" : subtitle;
        return this;
    }

    public int step(String title, String explanation, double durationSeconds) {
        int index = steps.size() + 1;
        steps.add(new ScenarioStep(index, title, explanation, durationSeconds));
        return index;
    }

    public int step(String title, String explanation) {
        return step(title, explanation, 1.2);
    }

    public ScenarioModel add(ScenarioItem item) {
        if (item != null) {
            items.add(item);
        }
        return this;
    }

    public ScenarioModel footer(String line) {
        if (line != null && !line.trim().isEmpty()) {
            footer.add(line);
        }
        return this;
    }

    public ScenarioModel key(String name, Complex gamma) {
        if (name != null && gamma != null) {
            keyPoints.put(name, gamma);
        }
        return this;
    }

    public int stepCount() {
        return Math.max(1, steps.size());
    }

    public double totalDuration(double pauseBetweenSeconds) {
        double total = 0;
        for (ScenarioStep s : steps) {
            total += s.durationSeconds();
        }
        if (steps.size() > 1) {
            total += Math.max(0, pauseBetweenSeconds) * (steps.size() - 1);
        }
        return Math.max(0.001, total);
    }

    public ScenarioStep stepAt(int index) {
        if (steps.isEmpty()) {
            return null;
        }
        int i = Math.max(1, Math.min(steps.size(), index));
        return steps.get(i - 1);
    }
}
