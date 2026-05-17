# Code Follow Focus

Code Follow Focus is a VS Code extension prototype for following reference code while typing.

It shows reference code in the Explorer sidebar, highlights the next token to type, and tracks progress from the current editor cursor. It listens to VS Code document changes, so autocomplete, paste, undo, and delete are handled by resyncing against the editor text instead of reading global keyboard input.

## Usage

1. Open the Code Follow Focus view in the Explorer sidebar.
2. Paste reference code into the reference textarea.
3. To start from the middle of the reference, place the textarea cursor at that point and click `Set Ref Start At Text Cursor`.
4. Place the editor cursor where you want to type.
5. Click `Start From Editor Cursor`.

You can also open or select a source file and click `Use Active Selection` to load the current selection, or the whole active file when there is no selection, as the reference.

## Behavior

- Whitespace differences are ignored by default.
- Words, numbers, and symbols are matched in order.
- The extension does not listen to global keyboard input.
- The extension does not upload reference code or use any network service.

## Development

```powershell
npm install
npm run compile
npm test
```

Open this folder in VS Code and press `F5` to launch an Extension Development Host.

## Packaging

```powershell
npm run package
```

Install the generated `.vsix` through `Extensions: Install from VSIX...`.
