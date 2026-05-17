# Code Follow Focus

Code Follow Focus helps you follow reference code while typing.

This repository contains two local editor plugins:

- `vscode/`: VS Code extension
- `intellij/`: IntelliJ IDEA plugin

Prebuilt installable artifacts are under `dist/`:

- `dist/vscode/code-follow-focus-vscode-0.0.1.vsix`
- `dist/intellij/code-follow-focus-intellij-0.0.3.zip`

## VS Code

Install the VSIX through:

```text
Extensions -> ... -> Install from VSIX...
```

Then open the `Code Follow Focus` view in the Explorer sidebar.

## IntelliJ IDEA

Install the plugin zip through:

```text
Settings -> Plugins -> Gear icon -> Install Plugin from Disk...
```

Then open the `Code Follow Focus` tool window.

## Development

VS Code:

```powershell
cd vscode
npm install
npm run compile
npm test
npm run package
```

IntelliJ IDEA:

```powershell
cd intellij
.\gradlew.bat test
.\gradlew.bat buildPlugin
.\gradlew.bat verifyPluginStructure
```

Neither plugin listens to global keyboard input. They track editor document changes inside the host editor.
