import * as vscode from "vscode";
import { MatchResult } from "./matcher";

export type SidebarMessage =
  | { type: "setReference"; value: string }
  | { type: "setReferenceStart"; offset: number }
  | { type: "start" }
  | { type: "stop" }
  | { type: "reset" }
  | { type: "useActiveSelection" };

export interface SidebarController {
  onMessage(message: SidebarMessage): void;
}

export class FollowFocusSidebar implements vscode.WebviewViewProvider {
  public static readonly viewType = "codeFollowFocus.sidebar";

  private view: vscode.WebviewView | undefined;
  private referenceText = "";
  private referenceStartOffset = 0;
  private result: MatchResult | undefined;

  public constructor(private readonly controller: SidebarController) {}

  public resolveWebviewView(webviewView: vscode.WebviewView): void {
    this.view = webviewView;
    webviewView.webview.options = {
      enableScripts: true
    };

    webviewView.webview.html = this.getHtml(webviewView.webview);
    webviewView.webview.onDidReceiveMessage((message: SidebarMessage) => {
      this.controller.onMessage(message);
    });
    this.postState();
  }

  public setReferenceText(referenceText: string): void {
    this.referenceText = referenceText;
    this.referenceStartOffset = clampOffset(this.referenceStartOffset, referenceText);
    this.postState();
  }

  public getReferenceText(): string {
    return this.referenceText;
  }

  public setReferenceStartOffset(offset: number): void {
    this.referenceStartOffset = clampOffset(offset, this.referenceText);
    this.postState();
  }

  public getReferenceStartOffset(): number {
    return this.referenceStartOffset;
  }

  public setResult(result: MatchResult): void {
    this.result = result;
    this.postState();
  }

  private postState(): void {
    this.view?.webview.postMessage({
      type: "state",
      referenceText: this.referenceText,
      referenceStartOffset: this.referenceStartOffset,
      result: this.result
    });
  }

  private getHtml(webview: vscode.Webview): string {
    const nonce = getNonce();
    const cspSource = webview.cspSource;

    return /* html */ `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src ${cspSource} 'unsafe-inline'; script-src 'nonce-${nonce}';">
  <title>Code Follow Focus</title>
  <style>
    :root {
      --bg: var(--vscode-sideBar-background);
      --text: var(--vscode-sideBar-foreground);
      --muted: var(--vscode-descriptionForeground);
      --border: var(--vscode-panel-border);
      --input: var(--vscode-input-background);
      --inputText: var(--vscode-input-foreground);
      --button: var(--vscode-button-background);
      --buttonText: var(--vscode-button-foreground);
      --buttonHover: var(--vscode-button-hoverBackground);
      --focus: var(--vscode-editor-findMatchHighlightBackground);
      --focusBorder: var(--vscode-focusBorder);
      --bad: var(--vscode-errorForeground);
      --done: var(--vscode-disabledForeground);
    }

    * {
      box-sizing: border-box;
    }

    body {
      margin: 0;
      padding: 12px;
      background: var(--bg);
      color: var(--text);
      font-family: var(--vscode-font-family);
      font-size: var(--vscode-font-size);
    }

    textarea,
    button {
      font: inherit;
    }

    .stack {
      display: grid;
      gap: 10px;
    }

    .label,
    .startMark {
      color: var(--muted);
      font-size: 12px;
      line-height: 1.45;
    }

    textarea {
      width: 100%;
      min-height: 130px;
      resize: vertical;
      border: 1px solid var(--border);
      background: var(--input);
      color: var(--inputText);
      padding: 8px;
      font-family: var(--vscode-editor-font-family);
      line-height: 1.45;
    }

    button {
      border: 0;
      border-radius: 2px;
      padding: 7px 9px;
      cursor: pointer;
      background: var(--button);
      color: var(--buttonText);
      min-height: 30px;
    }

    button:hover {
      background: var(--buttonHover);
    }

    .actions {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 8px;
    }

    .actions button:first-child,
    .actions button:nth-child(2),
    .actions button:nth-child(3) {
      grid-column: 1 / -1;
    }

    .stats {
      display: grid;
      grid-template-columns: 1fr 1fr;
      border: 1px solid var(--border);
    }

    .stat {
      padding: 8px;
      border-right: 1px solid var(--border);
      border-bottom: 1px solid var(--border);
    }

    .stat:nth-child(2n) {
      border-right: 0;
    }

    .stat:nth-last-child(-n + 2) {
      border-bottom: 0;
    }

    .stat strong {
      display: block;
      font-size: 16px;
    }

    .stat span {
      color: var(--muted);
      font-size: 11px;
    }

    .message {
      color: var(--muted);
      line-height: 1.45;
    }

    .message.bad {
      color: var(--bad);
    }

    .reader {
      border: 1px solid var(--border);
      padding: 10px;
      min-height: 180px;
      max-height: 45vh;
      overflow: auto;
      white-space: pre-wrap;
      overflow-wrap: anywhere;
      font-family: var(--vscode-editor-font-family);
      line-height: 1.7;
    }

    .unit {
      border-radius: 2px;
    }

    .unit.done {
      color: var(--done);
      opacity: 0.72;
    }

    .unit.todo {
      opacity: 0.45;
    }

    .unit.focus {
      background: var(--focus);
      outline: 1px solid var(--focusBorder);
      opacity: 1;
    }

    .unit.error {
      color: var(--bad);
      outline-color: var(--bad);
    }
  </style>
</head>
<body>
  <main class="stack">
    <label class="stack">
      <span class="label">Reference code</span>
      <textarea id="reference" spellcheck="false" placeholder="Paste the reference code here"></textarea>
      <span id="startMark" class="startMark">Reference start: 0</span>
    </label>

    <div class="actions">
      <button id="setReferenceStart" type="button">Set Ref Start At Text Cursor</button>
      <button id="start" type="button">Start From Editor Cursor</button>
      <button id="useActiveSelection" type="button">Use Active Selection</button>
      <button id="stop" type="button">Stop</button>
      <button id="reset" type="button">Reset</button>
    </div>

    <section class="stats">
      <div class="stat"><strong id="progress">0%</strong><span>Progress</span></div>
      <div class="stat"><strong id="position">0 / 0</strong><span>Token</span></div>
      <div class="stat"><strong id="status">Idle</strong><span>Status</span></div>
      <div class="stat"><strong id="next">-</strong><span>Next</span></div>
    </section>

    <div id="message" class="message">Paste reference code, set the reference start if needed, then start from the editor cursor.</div>
    <section id="reader" class="reader"></section>
  </main>

  <script nonce="${nonce}">
    const vscode = acquireVsCodeApi();
    const els = {
      reference: document.querySelector("#reference"),
      setReferenceStart: document.querySelector("#setReferenceStart"),
      start: document.querySelector("#start"),
      stop: document.querySelector("#stop"),
      reset: document.querySelector("#reset"),
      useActiveSelection: document.querySelector("#useActiveSelection"),
      startMark: document.querySelector("#startMark"),
      progress: document.querySelector("#progress"),
      position: document.querySelector("#position"),
      status: document.querySelector("#status"),
      next: document.querySelector("#next"),
      message: document.querySelector("#message"),
      reader: document.querySelector("#reader")
    };

    let applyingState = false;

    els.reference.addEventListener("input", () => {
      if (applyingState) return;
      vscode.postMessage({ type: "setReference", value: els.reference.value });
    });
    els.setReferenceStart.addEventListener("click", () => {
      vscode.postMessage({ type: "setReferenceStart", offset: els.reference.selectionStart || 0 });
    });
    els.start.addEventListener("click", () => vscode.postMessage({ type: "start" }));
    els.useActiveSelection.addEventListener("click", () => vscode.postMessage({ type: "useActiveSelection" }));
    els.stop.addEventListener("click", () => vscode.postMessage({ type: "stop" }));
    els.reset.addEventListener("click", () => vscode.postMessage({ type: "reset" }));

    window.addEventListener("message", (event) => {
      const message = event.data;
      if (message.type !== "state") return;

      applyingState = true;
      els.reference.value = message.referenceText || "";
      applyingState = false;
      els.startMark.textContent = "Reference start: " + (message.referenceStartOffset || 0);
      render(message.result);
    });

    function render(result) {
      if (!result) {
        els.reader.textContent = "Reference code will appear here.";
        return;
      }

      els.progress.textContent = result.progress + "%";
      els.position.textContent = result.completedCodeTokens + " / " + result.totalCodeTokens;
      els.status.textContent = statusLabel(result.status);
      els.next.textContent = result.expected || "-";
      els.message.textContent = result.message;
      els.message.className = result.status === "mismatch" ? "message bad" : "message";

      els.reader.innerHTML = result.units.map((unit, index) => {
        const state = unitState(index, result);
        return '<span class="unit ' + state + '">' + escapeHtml(unit.text) + '</span>';
      }).join("");

      const focus = els.reader.querySelector(".focus");
      if (focus) {
        focus.scrollIntoView({ block: "center", inline: "nearest" });
      }
    }

    function unitState(index, result) {
      if (result.status === "complete") return "done";
      if (index === result.currentUnitIndex) {
        return result.status === "mismatch" ? "focus error" : "focus";
      }
      if (index < result.currentUnitIndex) return "done";
      return "todo";
    }

    function statusLabel(status) {
      const labels = {
        idle: "Idle",
        tracking: "Tracking",
        complete: "Complete",
        mismatch: "Mismatch",
        emptyReference: "No ref",
        outOfRange: "Out of range",
        noEditor: "No editor"
      };
      return labels[status] || status;
    }

    function escapeHtml(value) {
      return value
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;");
    }
  </script>
</body>
</html>`;
  }
}

function clampOffset(offset: number, text: string): number {
  return Math.max(0, Math.min(offset, text.length));
}

function getNonce(): string {
  const chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
  let value = "";
  for (let index = 0; index < 32; index += 1) {
    value += chars.charAt(Math.floor(Math.random() * chars.length));
  }
  return value;
}
