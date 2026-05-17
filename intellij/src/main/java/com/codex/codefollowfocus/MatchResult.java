package com.codex.codefollowfocus;

import java.util.List;

public final class MatchResult {
    public enum Status {
        IDLE,
        TRACKING,
        COMPLETE,
        MISMATCH,
        EMPTY_REFERENCE,
        OUT_OF_RANGE,
        NO_EDITOR
    }

    private final List<ReferenceUnit> units;
    private final Status status;
    private final int completedCodeTokens;
    private final int totalCodeTokens;
    private final int currentUnitIndex;
    private final Integer currentCodeIndex;
    private final int progress;
    private final String message;
    private final String expected;
    private final String actual;

    public MatchResult(
        List<ReferenceUnit> units,
        Status status,
        int completedCodeTokens,
        int totalCodeTokens,
        int currentUnitIndex,
        Integer currentCodeIndex,
        int progress,
        String message,
        String expected,
        String actual
    ) {
        this.units = units;
        this.status = status;
        this.completedCodeTokens = completedCodeTokens;
        this.totalCodeTokens = totalCodeTokens;
        this.currentUnitIndex = currentUnitIndex;
        this.currentCodeIndex = currentCodeIndex;
        this.progress = progress;
        this.message = message;
        this.expected = expected;
        this.actual = actual;
    }

    public List<ReferenceUnit> getUnits() {
        return units;
    }

    public Status getStatus() {
        return status;
    }

    public int getCompletedCodeTokens() {
        return completedCodeTokens;
    }

    public int getTotalCodeTokens() {
        return totalCodeTokens;
    }

    public int getCurrentUnitIndex() {
        return currentUnitIndex;
    }

    public Integer getCurrentCodeIndex() {
        return currentCodeIndex;
    }

    public int getProgress() {
        return progress;
    }

    public String getMessage() {
        return message;
    }

    public String getExpected() {
        return expected;
    }

    public String getActual() {
        return actual;
    }
}
