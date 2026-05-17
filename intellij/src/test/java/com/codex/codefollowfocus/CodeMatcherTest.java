package com.codex.codefollowfocus;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class CodeMatcherTest {
    @Test
    void advancesThroughExactTypedCode() {
        MatchResult result = CodeMatcher.matchReference("console.log(message);", "console.log");

        assertEquals(MatchResult.Status.TRACKING, result.getStatus());
        assertEquals(3, result.getCompletedCodeTokens());
        assertEquals("(", result.getExpected());
    }

    @Test
    void keepsPartialTokenFocusedWithoutMismatch() {
        MatchResult result = CodeMatcher.matchReference("console.log(message);", "conso");

        assertEquals(MatchResult.Status.TRACKING, result.getStatus());
        assertEquals(0, result.getCompletedCodeTokens());
        assertEquals("console", result.getExpected());
        assertEquals("conso", result.getActual());
    }

    @Test
    void ignoresWhitespaceDifferences() {
        MatchResult result = CodeMatcher.matchReference(
            "function greet(name) {\n  return name;\n}",
            "function   greet ( name ) { return name ; }"
        );

        assertEquals(MatchResult.Status.COMPLETE, result.getStatus());
        assertEquals(100, result.getProgress());
    }

    @Test
    void detectsWrongPunctuation() {
        MatchResult result = CodeMatcher.matchReference("console.log(message);", "console.log(message],");

        assertEquals(MatchResult.Status.MISMATCH, result.getStatus());
        assertEquals(")", result.getExpected());
        assertEquals("]", result.getActual());
    }

    @Test
    void handlesPastedMultilineCode() {
        String reference = "const value = 1;\nconsole.log(value);";
        MatchResult result = CodeMatcher.matchReference(reference, reference);

        assertEquals(MatchResult.Status.COMPLETE, result.getStatus());
        assertEquals(result.getTotalCodeTokens(), result.getCompletedCodeTokens());
    }
}
