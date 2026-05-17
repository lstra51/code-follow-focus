# Code Follow Focus for IntelliJ IDEA

Code Follow Focus is an IntelliJ IDEA plugin prototype for following reference code while typing.

It provides a right-side tool window with reference code, a reference start marker, and progress feedback. It listens to IntelliJ editor document and caret events, so autocomplete, paste, undo, and delete are handled by resyncing against the active editor text instead of reading global keyboard input.

## Usage

1. Open the `Code Follow Focus` tool window.
2. Paste reference code into the reference textarea.
3. To start from the middle of the reference, place the textarea cursor at that point and click `设参考起点`.
4. Place the editor cursor where you want to type.
5. Click `从光标开始`.
6. The tool window enters focus mode automatically. Click `退出沉浸` to return to normal controls.

You can also open or select a source file and click `导入选区` to load the current selection, or the whole active file when there is no selection, as the reference.

## Development

```powershell
.\gradlew.bat test
.\gradlew.bat buildPlugin
```

The installable plugin zip will be generated under `build/distributions`.
