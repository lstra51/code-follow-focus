package com.codex.codefollowfocus;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CodeMatcher {
    private static final Pattern TOKEN_PATTERN = Pattern.compile(
        "\\s+|[A-Za-z_$][\\w$]*|\\d+(?:\\.\\d+)?|===|!==|=>|\\+\\+|--|\\+=|-=|\\*=|/=|%=|==|!=|<=|>=|&&|\\|\\||\\?\\?|\\.\\.\\.|.",
        Pattern.UNICODE_CHARACTER_CLASS | Pattern.DOTALL
    );
    private static final Pattern WHITESPACE = Pattern.compile("^\\s+$", Pattern.UNICODE_CHARACTER_CLASS);

    private CodeMatcher() {}

    public static List<ReferenceUnit> tokenizeReference(String text) {
        List<ReferenceUnit> units = new ArrayList<>();
        Matcher matcher = TOKEN_PATTERN.matcher(text);
        int codeIndex = 0;

        while (matcher.find()) {
            String value = matcher.group();
            if (WHITESPACE.matcher(value).matches()) {
                units.add(new ReferenceUnit(value, ReferenceUnit.Kind.WHITESPACE, null));
            } else {
                units.add(new ReferenceUnit(value, ReferenceUnit.Kind.CODE, codeIndex));
                codeIndex += 1;
            }
        }

        return units;
    }

    public static MatchResult matchReference(String referenceText, String typedText) {
        return matchReference(referenceText, typedText, MatchResult.Status.TRACKING);
    }

    public static MatchResult matchReference(String referenceText, String typedText, MatchResult.Status status) {
        List<ReferenceUnit> units = tokenizeReference(referenceText);
        List<CodeToken> codeTokens = collectCodeTokens(units);

        if (codeTokens.isEmpty()) {
            return buildResult(units, MatchResult.Status.EMPTY_REFERENCE, 0, null, "请先粘贴参考代码。", null, null);
        }

        if (status != MatchResult.Status.TRACKING) {
            return buildResult(units, status, 0, null, statusMessage(status), null, null);
        }

        List<String> typedTokens = collectTypedCodeTokens(typedText);
        int completed = 0;

        for (int index = 0; index < typedTokens.size(); index += 1) {
            String actual = typedTokens.get(index);

            if (index >= codeTokens.size()) {
                return buildResult(units, MatchResult.Status.MISMATCH, completed, null, "输入内容超出了参考代码。", null, actual);
            }

            String expected = codeTokens.get(index).text;
            if (actual.equals(expected)) {
                completed = index + 1;
                continue;
            }

            if (index == typedTokens.size() - 1 && isSafePartialToken(expected, actual)) {
                return buildResult(units, MatchResult.Status.TRACKING, completed, index, "当前 token 尚未完成。", expected, actual);
            }

            return buildResult(units, MatchResult.Status.MISMATCH, completed, index, "这里和参考代码不一致。", expected, actual);
        }

        if (completed >= codeTokens.size()) {
            return buildResult(units, MatchResult.Status.COMPLETE, completed, null, "完成。", null, null);
        }

        return buildResult(units, MatchResult.Status.TRACKING, completed, completed, "正在跟敲。", codeTokens.get(completed).text, null);
    }

    private static List<CodeToken> collectCodeTokens(List<ReferenceUnit> units) {
        List<CodeToken> tokens = new ArrayList<>();
        for (int index = 0; index < units.size(); index += 1) {
            ReferenceUnit unit = units.get(index);
            if (unit.getKind() == ReferenceUnit.Kind.CODE) {
                tokens.add(new CodeToken(unit.getText(), index));
            }
        }
        return tokens;
    }

    private static List<String> collectTypedCodeTokens(String text) {
        List<String> tokens = new ArrayList<>();
        Matcher matcher = TOKEN_PATTERN.matcher(text);

        while (matcher.find()) {
            String value = matcher.group();
            if (!WHITESPACE.matcher(value).matches()) {
                tokens.add(value);
            }
        }

        return tokens;
    }

    private static boolean isSafePartialToken(String expected, String actual) {
        return !actual.isEmpty() && actual.length() < expected.length() && expected.startsWith(actual);
    }

    private static MatchResult buildResult(
        List<ReferenceUnit> units,
        MatchResult.Status status,
        int completedCodeTokens,
        Integer partialCodeIndex,
        String message,
        String expected,
        String actual
    ) {
        List<CodeToken> codeTokens = collectCodeTokens(units);
        int totalCodeTokens = codeTokens.size();
        Integer currentCodeIndex = status == MatchResult.Status.COMPLETE || totalCodeTokens == 0
            ? null
            : partialCodeIndex != null ? partialCodeIndex : Math.min(completedCodeTokens, totalCodeTokens - 1);
        int currentUnitIndex = currentCodeIndex == null ? units.size() : codeTokens.get(currentCodeIndex).unitIndex;
        int progress = totalCodeTokens == 0 ? 0 : Math.round((completedCodeTokens * 100.0f) / totalCodeTokens);

        return new MatchResult(
            units,
            status,
            completedCodeTokens,
            totalCodeTokens,
            currentUnitIndex,
            currentCodeIndex,
            progress,
            message,
            expected,
            actual
        );
    }

    private static String statusMessage(MatchResult.Status status) {
        return switch (status) {
            case IDLE -> "准备就绪。";
            case OUT_OF_RANGE -> "光标在目标起点之前。";
            case NO_EDITOR -> "请切回开始跟踪的编辑器。";
            case EMPTY_REFERENCE -> "请先粘贴参考代码。";
            case COMPLETE -> "完成。";
            case MISMATCH -> "这里和参考代码不一致。";
            case TRACKING -> "正在跟敲。";
        };
    }

    private record CodeToken(String text, int unitIndex) {}
}
