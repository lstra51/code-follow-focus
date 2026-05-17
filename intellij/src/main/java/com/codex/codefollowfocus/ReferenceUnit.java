package com.codex.codefollowfocus;

public final class ReferenceUnit {
    public enum Kind {
        WHITESPACE,
        CODE
    }

    private final String text;
    private final Kind kind;
    private final Integer codeIndex;

    public ReferenceUnit(String text, Kind kind, Integer codeIndex) {
        this.text = text;
        this.kind = kind;
        this.codeIndex = codeIndex;
    }

    public String getText() {
        return text;
    }

    public Kind getKind() {
        return kind;
    }

    public Integer getCodeIndex() {
        return codeIndex;
    }
}
