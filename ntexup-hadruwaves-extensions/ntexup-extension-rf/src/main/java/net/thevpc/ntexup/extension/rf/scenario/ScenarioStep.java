package net.thevpc.ntexup.extension.rf.scenario;

/** One narration step of a matching scenario. */
public final class ScenarioStep {
    private final int index;
    private final String title;
    private final String explanation;
    private final double durationSeconds;

    public ScenarioStep(int index, String title, String explanation, double durationSeconds) {
        this.index = index;
        this.title = title;
        this.explanation = explanation;
        this.durationSeconds = durationSeconds > 0 ? durationSeconds : 1.2;
    }

    public int index() {
        return index;
    }

    public String title() {
        return title;
    }

    public String explanation() {
        return explanation;
    }

    public double durationSeconds() {
        return durationSeconds;
    }
}
