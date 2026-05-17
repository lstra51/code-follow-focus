export type UnitKind = "whitespace" | "code";
export type MatchStatus = "idle" | "tracking" | "complete" | "mismatch" | "emptyReference" | "outOfRange" | "noEditor";

export interface ReferenceUnit {
  text: string;
  kind: UnitKind;
  codeIndex: number | null;
}

export interface MatchResult {
  units: ReferenceUnit[];
  status: MatchStatus;
  completedCodeTokens: number;
  totalCodeTokens: number;
  currentUnitIndex: number;
  currentCodeIndex: number | null;
  progress: number;
  message: string;
  expected: string | null;
  actual: string | null;
}

interface CodeToken {
  text: string;
  unitIndex: number;
}

const tokenPattern = /\s+|[A-Za-z_$][\w$]*|\d+(?:\.\d+)?|===|!==|=>|\+\+|--|\+=|-=|\*=|\/=|%=|==|!=|<=|>=|&&|\|\||\?\?|\.\.\.|./gu;

export function tokenizeReference(text: string): ReferenceUnit[] {
  let codeIndex = 0;
  return Array.from(text.matchAll(tokenPattern), (match) => {
    const value = match[0];
    if (/^\s+$/u.test(value)) {
      return {
        text: value,
        kind: "whitespace",
        codeIndex: null
      };
    }

    const unit: ReferenceUnit = {
      text: value,
      kind: "code",
      codeIndex
    };
    codeIndex += 1;
    return unit;
  });
}

export function matchReference(referenceText: string, typedText: string, status: MatchStatus = "tracking"): MatchResult {
  const units = tokenizeReference(referenceText);
  const codeTokens = collectCodeTokens(units);

  if (codeTokens.length === 0) {
    return buildResult(units, "emptyReference", 0, null, "先在侧栏粘贴参考代码。", null, null);
  }

  if (status !== "tracking") {
    return buildResult(units, status, 0, null, statusMessage(status), null, null);
  }

  const typedTokens = collectTypedCodeTokens(typedText);
  let completed = 0;

  for (let index = 0; index < typedTokens.length; index += 1) {
    const actual = typedTokens[index];
    const expected = codeTokens[index]?.text;

    if (expected === undefined) {
      return buildResult(units, "mismatch", completed, null, "输入内容超出了参考代码。", null, actual);
    }

    if (actual === expected) {
      completed = index + 1;
      continue;
    }

    if (index === typedTokens.length - 1 && isSafePartialToken(expected, actual)) {
      return buildResult(units, "tracking", completed, index, "当前 token 尚未完成。", expected, actual);
    }

    return buildResult(units, "mismatch", completed, index, "这里和参考代码不一致。", expected, actual);
  }

  if (completed >= codeTokens.length) {
    return buildResult(units, "complete", completed, null, "完成。", null, null);
  }

  return buildResult(units, "tracking", completed, completed, "正在跟敲。", codeTokens[completed].text, null);
}

function collectCodeTokens(units: ReferenceUnit[]): CodeToken[] {
  return units.flatMap((unit, unitIndex) => {
    if (unit.kind !== "code") {
      return [];
    }

    return [{
      text: unit.text,
      unitIndex
    }];
  });
}

function collectTypedCodeTokens(text: string): string[] {
  return Array.from(text.matchAll(tokenPattern), (match) => match[0]).filter((token) => !/^\s+$/u.test(token));
}

function isSafePartialToken(expected: string, actual: string): boolean {
  return actual.length > 0 && actual.length < expected.length && expected.startsWith(actual);
}

function buildResult(
  units: ReferenceUnit[],
  status: MatchStatus,
  completedCodeTokens: number,
  partialCodeIndex: number | null,
  message: string,
  expected: string | null,
  actual: string | null
): MatchResult {
  const codeTokens = collectCodeTokens(units);
  const totalCodeTokens = codeTokens.length;
  const currentCodeIndex = status === "complete" || totalCodeTokens === 0
    ? null
    : partialCodeIndex ?? Math.min(completedCodeTokens, totalCodeTokens - 1);
  const currentUnitIndex = currentCodeIndex === null
    ? units.length
    : codeTokens[currentCodeIndex]?.unitIndex ?? units.length;

  return {
    units,
    status,
    completedCodeTokens,
    totalCodeTokens,
    currentUnitIndex,
    currentCodeIndex,
    progress: totalCodeTokens === 0 ? 0 : Math.round((completedCodeTokens / totalCodeTokens) * 100),
    message,
    expected,
    actual
  };
}

function statusMessage(status: MatchStatus): string {
  switch (status) {
    case "idle":
      return "准备好后，从当前光标开始。";
    case "outOfRange":
      return "光标在起点之前，跟踪已暂停。";
    case "noEditor":
      return "请切回开始跟踪的编辑器。";
    case "emptyReference":
      return "先在侧栏粘贴参考代码。";
    case "complete":
      return "完成。";
    case "mismatch":
      return "这里和参考代码不一致。";
    case "tracking":
      return "正在跟敲。";
  }
}
