import { describe, expect, it } from "vitest";
import { matchReference } from "../src/matcher";

describe("matchReference", () => {
  it("advances through exact typed code", () => {
    const result = matchReference("console.log(message);", "console.log");

    expect(result.status).toBe("tracking");
    expect(result.completedCodeTokens).toBe(3);
    expect(result.expected).toBe("(");
  });

  it("keeps a partial token focused without marking mismatch", () => {
    const result = matchReference("console.log(message);", "conso");

    expect(result.status).toBe("tracking");
    expect(result.completedCodeTokens).toBe(0);
    expect(result.expected).toBe("console");
    expect(result.actual).toBe("conso");
  });

  it("ignores whitespace differences", () => {
    const result = matchReference("function greet(name) {\n  return name;\n}", "function   greet ( name ) { return name ; }");

    expect(result.status).toBe("complete");
    expect(result.progress).toBe(100);
  });

  it("detects missing or wrong punctuation", () => {
    const result = matchReference("console.log(message);", "console.log(message)");

    expect(result.status).toBe("tracking");
    expect(result.expected).toBe(";");

    const wrong = matchReference("console.log(message);", "console.log(message],");
    expect(wrong.status).toBe("mismatch");
    expect(wrong.expected).toBe(")");
    expect(wrong.actual).toBe("]");
  });

  it("handles pasted multiline code", () => {
    const reference = "const value = 1;\nconsole.log(value);";
    const result = matchReference(reference, reference);

    expect(result.status).toBe("complete");
    expect(result.completedCodeTokens).toBe(result.totalCodeTokens);
  });
});
