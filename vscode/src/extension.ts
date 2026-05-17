import * as vscode from "vscode";
import { matchReference, MatchResult } from "./matcher";
import { FollowFocusSidebar, SidebarController, SidebarMessage } from "./sidebar";

const referenceStorageKey = "codeFollowFocus.referenceText";
const referenceStartStorageKey = "codeFollowFocus.referenceStartOffset";

interface FollowSession {
  documentUri: string;
  startOffset: number;
  active: boolean;
}

export function activate(context: vscode.ExtensionContext): void {
  const controller = new FollowFocusController(context);
  controller.activate();
}

export function deactivate(): void {
  // VS Code disposes subscriptions registered in the extension context.
}

class FollowFocusController implements SidebarController {
  private readonly sidebar = new FollowFocusSidebar(this);
  private readonly statusBar = vscode.window.createStatusBarItem(vscode.StatusBarAlignment.Left, 100);
  private session: FollowSession | undefined;

  public constructor(private readonly context: vscode.ExtensionContext) {}

  public activate(): void {
    const storedReference = this.context.workspaceState.get<string>(referenceStorageKey, "");
    const storedReferenceStart = this.context.workspaceState.get<number>(referenceStartStorageKey, 0);
    this.sidebar.setReferenceText(storedReference);
    this.sidebar.setReferenceStartOffset(storedReferenceStart);
    this.sidebar.setResult(matchReference(this.getActiveReferenceText(), "", "idle"));

    this.statusBar.name = "Code Follow Focus";
    this.statusBar.command = "codeFollowFocus.startFromCursor";
    this.statusBar.text = "$(target) Follow Focus";
    this.statusBar.tooltip = "Start following reference code from the active editor cursor.";
    this.statusBar.show();

    this.context.subscriptions.push(
      this.statusBar,
      vscode.window.registerWebviewViewProvider(FollowFocusSidebar.viewType, this.sidebar),
      vscode.commands.registerCommand("codeFollowFocus.startFromCursor", () => this.startFromCursor()),
      vscode.commands.registerCommand("codeFollowFocus.stop", () => this.stop()),
      vscode.commands.registerCommand("codeFollowFocus.resetReference", () => this.resetReference()),
      vscode.commands.registerCommand("codeFollowFocus.useActiveSelection", () => this.useActiveSelectionAsReference()),
      vscode.workspace.onDidChangeTextDocument((event) => this.onDocumentChanged(event)),
      vscode.window.onDidChangeTextEditorSelection(() => this.updateTrackingState()),
      vscode.window.onDidChangeActiveTextEditor(() => this.updateTrackingState())
    );
  }

  public onMessage(message: SidebarMessage): void {
    switch (message.type) {
      case "setReference":
        this.setReference(message.value);
        break;
      case "setReferenceStart":
        this.setReferenceStart(message.offset);
        break;
      case "start":
        this.startFromCursor();
        break;
      case "stop":
        this.stop();
        break;
      case "reset":
        this.resetReference();
        break;
      case "useActiveSelection":
        this.useActiveSelectionAsReference();
        break;
    }
  }

  private setReference(value: string): void {
    this.sidebar.setReferenceText(value);
    this.context.workspaceState.update(referenceStorageKey, value);
    this.context.workspaceState.update(referenceStartStorageKey, this.sidebar.getReferenceStartOffset());
    this.updateTrackingState();
  }

  private setReferenceStart(offset: number): void {
    this.sidebar.setReferenceStartOffset(offset);
    this.context.workspaceState.update(referenceStartStorageKey, this.sidebar.getReferenceStartOffset());
    this.updateTrackingState();
  }

  private startFromCursor(): void {
    const editor = vscode.window.activeTextEditor;
    const referenceText = this.getActiveReferenceText();

    if (!referenceText.trim()) {
      vscode.window.showWarningMessage("Paste reference code and make sure the reference start is not at the end.");
      this.sidebar.setResult(matchReference(referenceText, "", "emptyReference"));
      return;
    }

    if (!editor) {
      vscode.window.showWarningMessage("Open an editor and place the cursor at the target start.");
      this.sidebar.setResult(matchReference(referenceText, "", "noEditor"));
      return;
    }

    this.session = {
      documentUri: editor.document.uri.toString(),
      startOffset: editor.document.offsetAt(editor.selection.active),
      active: true
    };
    this.updateTrackingState();
  }

  private stop(): void {
    this.session = undefined;
    const referenceText = this.getActiveReferenceText();
    this.sidebar.setResult(matchReference(referenceText, "", "idle"));
    this.updateStatusBar(undefined);
  }

  private resetReference(): void {
    this.session = undefined;
    this.sidebar.setReferenceStartOffset(0);
    this.setReference("");
    this.sidebar.setResult(matchReference("", "", "emptyReference"));
    this.updateStatusBar(undefined);
  }

  private useActiveSelectionAsReference(): void {
    const editor = vscode.window.activeTextEditor;
    if (!editor) {
      vscode.window.showWarningMessage("Open a file or select code first.");
      return;
    }

    const referenceText = editor.selection.isEmpty
      ? editor.document.getText()
      : editor.document.getText(editor.selection);

    this.sidebar.setReferenceStartOffset(0);
    this.setReference(referenceText);
    vscode.window.showInformationMessage("Reference code loaded from the active editor.");
  }

  private onDocumentChanged(event: vscode.TextDocumentChangeEvent): void {
    if (!this.session || event.document.uri.toString() !== this.session.documentUri) {
      return;
    }

    this.updateTrackingState();
  }

  private updateTrackingState(): void {
    const referenceText = this.getActiveReferenceText();

    if (!referenceText.trim()) {
      const result = matchReference(referenceText, "", "emptyReference");
      this.sidebar.setResult(result);
      this.updateStatusBar(result);
      return;
    }

    if (!this.session?.active) {
      const result = matchReference(referenceText, "", "idle");
      this.sidebar.setResult(result);
      this.updateStatusBar(result);
      return;
    }

    const editor = vscode.window.activeTextEditor;
    if (!editor || editor.document.uri.toString() !== this.session.documentUri) {
      const result = matchReference(referenceText, "", "noEditor");
      this.sidebar.setResult(result);
      this.updateStatusBar(result);
      return;
    }

    const currentOffset = editor.document.offsetAt(editor.selection.active);
    if (currentOffset < this.session.startOffset) {
      const result = matchReference(referenceText, "", "outOfRange");
      this.sidebar.setResult(result);
      this.updateStatusBar(result);
      return;
    }

    const start = editor.document.positionAt(this.session.startOffset);
    const end = editor.selection.active;
    const typedText = editor.document.getText(new vscode.Range(start, end));
    const result = matchReference(referenceText, typedText);
    this.sidebar.setResult(result);
    this.updateStatusBar(result);
  }

  private getActiveReferenceText(): string {
    return this.sidebar.getReferenceText().slice(this.sidebar.getReferenceStartOffset());
  }

  private updateStatusBar(result: MatchResult | undefined): void {
    if (!result) {
      this.statusBar.text = "$(target) Follow Focus";
      this.statusBar.tooltip = "Start following reference code from the active editor cursor.";
      return;
    }

    const icon = result.status === "mismatch" ? "$(error)" : result.status === "complete" ? "$(check)" : "$(target)";
    this.statusBar.text = `${icon} Follow ${result.progress}%`;
    this.statusBar.tooltip = result.message;
  }
}
