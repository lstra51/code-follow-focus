package com.codex.codefollowfocus;

import com.intellij.openapi.Disposable;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.editor.EditorFactory;
import com.intellij.openapi.editor.RangeMarker;
import com.intellij.openapi.editor.event.CaretEvent;
import com.intellij.openapi.editor.event.CaretListener;
import com.intellij.openapi.editor.event.DocumentEvent;
import com.intellij.openapi.editor.event.DocumentListener;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.util.TextRange;
import com.intellij.ide.util.PropertiesComponent;
import org.jetbrains.annotations.NotNull;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FlowLayout;
import java.awt.Rectangle;
import java.util.Objects;

public final class CodeFollowFocusToolWindow implements Disposable {
    private static final String REFERENCE_KEY = "codeFollowFocus.referenceText";
    private static final String REFERENCE_START_KEY = "codeFollowFocus.referenceStartOffset";

    private final Project project;
    private final JPanel root = new JPanel(new BorderLayout(8, 8));
    private final JPanel setupPanel = new JPanel(new BorderLayout(6, 6));
    private final JPanel focusHeader = new JPanel(new BorderLayout(6, 6));
    private final JTextArea referenceArea = new JTextArea();
    private final JTextPane readerPane = new JTextPane();
    private final JScrollPane readerScrollPane = new JScrollPane(readerPane);
    private final JLabel referenceStartLabel = new JLabel("参考起点：0");
    private final JLabel progressValue = new JLabel("0%");
    private final JLabel tokenValue = new JLabel("0 / 0");
    private final JLabel statusValue = new JLabel("待开始");
    private final JLabel nextValue = new JLabel("-");
    private final JLabel messageLabel = new JLabel("粘贴参考代码，设置起点，然后从编辑器光标开始。");
    private final JButton exitFocusButton = new JButton("退出沉浸");
    private final JButton enterFocusButton = new JButton("沉浸模式");
    private final Disposable listenerDisposable = Disposer.newDisposable("Code Follow Focus listeners");

    private FollowSession session;
    private int referenceStartOffset;
    private boolean focusMode;

    public CodeFollowFocusToolWindow(Project project) {
        this.project = project;
        buildUi();
        restoreState();
        installEditorListeners();
        updateTrackingState();
    }

    public JComponent getComponent() {
        return root;
    }

    public JComponent getPreferredFocusableComponent() {
        return referenceArea;
    }

    @Override
    public void dispose() {
        clearSession();
        Disposer.dispose(listenerDisposable);
    }

    private void buildUi() {
        root.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        Font editorFont = new Font(Font.MONOSPACED, Font.PLAIN, Math.max(12, referenceArea.getFont().getSize()));
        Font focusFont = editorFont.deriveFont(Font.PLAIN, Math.max(18f, editorFont.getSize2D() + 6f));
        referenceArea.setFont(editorFont);
        referenceArea.setLineWrap(false);
        referenceArea.setTabSize(4);
        referenceArea.setRows(7);

        readerPane.setEditable(false);
        readerPane.setFont(focusFont);
        readerPane.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        JPanel referencePanel = new JPanel(new BorderLayout(4, 4));
        referencePanel.add(new JLabel("参考代码"), BorderLayout.NORTH);
        referencePanel.add(new JScrollPane(referenceArea), BorderLayout.CENTER);
        referencePanel.add(referenceStartLabel, BorderLayout.SOUTH);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 4));
        JButton setReferenceStart = smallButton("设参考起点");
        JButton start = smallButton("从光标开始");
        JButton useActiveSelection = smallButton("导入选区");
        JButton stop = smallButton("停止");
        JButton reset = smallButton("重置");
        actions.add(setReferenceStart);
        actions.add(start);
        actions.add(useActiveSelection);
        actions.add(stop);
        actions.add(reset);
        actions.add(enterFocusButton);

        JPanel controls = new JPanel(new BorderLayout(8, 8));
        controls.add(actions, BorderLayout.CENTER);
        controls.add(messageLabel, BorderLayout.SOUTH);

        setupPanel.add(referencePanel, BorderLayout.CENTER);
        setupPanel.add(controls, BorderLayout.SOUTH);

        JPanel stats = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        stats.add(compactStat("进度", progressValue));
        stats.add(compactStat("Token", tokenValue));
        stats.add(compactStat("状态", statusValue));
        stats.add(compactStat("下一步", nextValue));
        focusHeader.add(stats, BorderLayout.CENTER);
        focusHeader.add(exitFocusButton, BorderLayout.EAST);

        root.add(setupPanel, BorderLayout.NORTH);
        root.add(focusHeader, BorderLayout.SOUTH);
        root.add(readerScrollPane, BorderLayout.CENTER);
        root.setMinimumSize(new Dimension(260, 500));

        referenceArea.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent event) {
                onReferenceChanged();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent event) {
                onReferenceChanged();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent event) {
                onReferenceChanged();
            }
        });

        setReferenceStart.addActionListener(event -> setReferenceStart(referenceArea.getCaretPosition()));
        start.addActionListener(event -> startFromEditorCursor());
        useActiveSelection.addActionListener(event -> useActiveSelectionAsReference());
        stop.addActionListener(event -> stop());
        reset.addActionListener(event -> resetReference());
        enterFocusButton.addActionListener(event -> setFocusMode(true));
        exitFocusButton.addActionListener(event -> setFocusMode(false));
        setFocusMode(false);
    }

    private JButton smallButton(String text) {
        JButton button = new JButton(text);
        button.setMargin(new java.awt.Insets(3, 8, 3, 8));
        button.setFocusable(false);
        return button;
    }

    private JPanel compactStat(String label, JLabel value) {
        JPanel panel = new JPanel(new BorderLayout(2, 0));
        JLabel labelComponent = new JLabel(label + " ");
        labelComponent.setForeground(UIManager.getColor("Label.disabledForeground"));
        value.setFont(value.getFont().deriveFont(Font.BOLD));
        panel.add(labelComponent, BorderLayout.WEST);
        panel.add(value, BorderLayout.CENTER);
        return panel;
    }

    private void restoreState() {
        PropertiesComponent properties = PropertiesComponent.getInstance(project);
        referenceArea.setText(properties.getValue(REFERENCE_KEY, ""));
        setReferenceStart(properties.getInt(REFERENCE_START_KEY, 0));
    }

    private void installEditorListeners() {
        EditorFactory.getInstance().getEventMulticaster().addDocumentListener(new DocumentListener() {
            @Override
            public void documentChanged(@NotNull DocumentEvent event) {
                updateTrackingState();
            }
        }, listenerDisposable);

        EditorFactory.getInstance().getEventMulticaster().addCaretListener(new CaretListener() {
            @Override
            public void caretPositionChanged(@NotNull CaretEvent event) {
                updateTrackingState();
            }
        }, listenerDisposable);
    }

    private void onReferenceChanged() {
        referenceStartOffset = clamp(referenceStartOffset, 0, referenceArea.getText().length());
        persistState();
        updateReferenceStartLabel();
        updateTrackingState();
    }

    private void setReferenceStart(int offset) {
        referenceStartOffset = clamp(offset, 0, referenceArea.getText().length());
        persistState();
        updateReferenceStartLabel();
        updateTrackingState();
    }

    private void startFromEditorCursor() {
        Editor editor = getSelectedEditor();
        String reference = getActiveReferenceText();

        if (reference.trim().isEmpty()) {
            applyResult(CodeMatcher.matchReference(reference, "", MatchResult.Status.EMPTY_REFERENCE));
            return;
        }

        if (editor == null) {
            applyResult(CodeMatcher.matchReference(reference, "", MatchResult.Status.NO_EDITOR));
            return;
        }

        replaceSession(editor.getDocument(), editor.getCaretModel().getOffset());
        setFocusMode(true);
        updateTrackingState();
    }

    private void stop() {
        clearSession();
        setFocusMode(false);
        applyResult(CodeMatcher.matchReference(getActiveReferenceText(), "", MatchResult.Status.IDLE));
    }

    private void resetReference() {
        clearSession();
        setFocusMode(false);
        referenceArea.setText("");
        setReferenceStart(0);
        applyResult(CodeMatcher.matchReference("", "", MatchResult.Status.EMPTY_REFERENCE));
    }

    private void useActiveSelectionAsReference() {
        Editor editor = getSelectedEditor();
        if (editor == null) {
            applyResult(CodeMatcher.matchReference("", "", MatchResult.Status.NO_EDITOR));
            return;
        }

        String selected = editor.getSelectionModel().getSelectedText();
        referenceArea.setText(selected == null ? editor.getDocument().getText() : selected);
        setReferenceStart(0);
    }

    private void updateTrackingState() {
        if (!SwingUtilities.isEventDispatchThread()) {
            ApplicationManager.getApplication().invokeLater(this::updateTrackingState, project.getDisposed());
            return;
        }

        String reference = getActiveReferenceText();
        if (reference.trim().isEmpty()) {
            applyResult(CodeMatcher.matchReference(reference, "", MatchResult.Status.EMPTY_REFERENCE));
            return;
        }

        if (session == null) {
            applyResult(CodeMatcher.matchReference(reference, "", MatchResult.Status.IDLE));
            return;
        }

        if (!session.startMarker.isValid()) {
            clearSession();
            applyResult(CodeMatcher.matchReference(reference, "", MatchResult.Status.OUT_OF_RANGE));
            return;
        }

        Editor editor = getSelectedEditor();
        if (editor == null || !Objects.equals(editor.getDocument(), session.document)) {
            applyResult(CodeMatcher.matchReference(reference, "", MatchResult.Status.NO_EDITOR));
            return;
        }

        int startOffset = session.startMarker.getStartOffset();
        int currentOffset = editor.getCaretModel().getOffset();
        if (currentOffset < startOffset) {
            applyResult(CodeMatcher.matchReference(reference, "", MatchResult.Status.OUT_OF_RANGE));
            return;
        }

        String typedText = editor.getDocument().getText(new TextRange(startOffset, currentOffset));
        applyResult(CodeMatcher.matchReference(reference, typedText));
    }

    private void applyResult(MatchResult result) {
        progressValue.setText(result.getProgress() + "%");
        tokenValue.setText(result.getCompletedCodeTokens() + " / " + result.getTotalCodeTokens());
        statusValue.setText(statusLabel(result.getStatus()));
        nextValue.setText(result.getExpected() == null ? "-" : visibleToken(result.getExpected()));
        messageLabel.setText(result.getMessage());
        messageLabel.setForeground(result.getStatus() == MatchResult.Status.MISMATCH ? Color.RED : UIManager.getColor("Label.foreground"));
        renderReference(result);
        if (result.getStatus() == MatchResult.Status.COMPLETE) {
            setFocusMode(false);
        }
    }

    private void renderReference(MatchResult result) {
        DefaultStyledDocument document = new DefaultStyledDocument();
        for (int index = 0; index < result.getUnits().size(); index += 1) {
            ReferenceUnit unit = result.getUnits().get(index);
            SimpleAttributeSet style = styleFor(index, result);
            try {
                document.insertString(document.getLength(), unit.getText(), style);
            } catch (BadLocationException ignored) {
                // Inserting into a fresh document should not fail.
            }
        }
        readerPane.setDocument(document);

        scrollToCurrentUnit(result);
    }

    private SimpleAttributeSet styleFor(int unitIndex, MatchResult result) {
        SimpleAttributeSet style = new SimpleAttributeSet();
        Color foreground = UIManager.getColor("TextPane.foreground");
        Color background = UIManager.getColor("TextPane.background");

        if (result.getStatus() == MatchResult.Status.COMPLETE || unitIndex < result.getCurrentUnitIndex()) {
            StyleConstants.setForeground(style, mix(foreground, background, 0.55));
        } else if (unitIndex == result.getCurrentUnitIndex()) {
            StyleConstants.setForeground(style, Color.BLACK);
            StyleConstants.setBackground(style, result.getStatus() == MatchResult.Status.MISMATCH ? new Color(255, 185, 185) : new Color(255, 225, 130));
            StyleConstants.setBold(style, true);
        } else {
            StyleConstants.setForeground(style, mix(foreground, background, 0.35));
        }

        return style;
    }

    private String getActiveReferenceText() {
        return referenceArea.getText().substring(referenceStartOffset);
    }

    private Editor getSelectedEditor() {
        return FileEditorManager.getInstance(project).getSelectedTextEditor();
    }

    private void persistState() {
        PropertiesComponent properties = PropertiesComponent.getInstance(project);
        properties.setValue(REFERENCE_KEY, referenceArea.getText());
        properties.setValue(REFERENCE_START_KEY, referenceStartOffset, 0);
    }

    private void updateReferenceStartLabel() {
        referenceStartLabel.setText("参考起点：" + referenceStartOffset);
    }

    private String statusLabel(MatchResult.Status status) {
        return switch (status) {
            case IDLE -> "待开始";
            case TRACKING -> "跟敲中";
            case COMPLETE -> "完成";
            case MISMATCH -> "不匹配";
            case EMPTY_REFERENCE -> "无参考";
            case OUT_OF_RANGE -> "越界";
            case NO_EDITOR -> "未聚焦";
        };
    }

    private void setFocusMode(boolean focusMode) {
        this.focusMode = focusMode;
        setupPanel.setVisible(!focusMode);
        exitFocusButton.setVisible(focusMode);
        enterFocusButton.setVisible(!focusMode);
        root.revalidate();
        root.repaint();
    }

    private void replaceSession(Document document, int startOffset) {
        clearSession();
        RangeMarker marker = document.createRangeMarker(startOffset, startOffset);
        marker.setGreedyToLeft(true);
        marker.setGreedyToRight(true);
        session = new FollowSession(document, marker);
    }

    private void clearSession() {
        if (session != null) {
            session.startMarker.dispose();
            session = null;
        }
    }

    private void scrollToCurrentUnit(MatchResult result) {
        int target = Math.max(0, Math.min(readerPane.getDocument().getLength(), unitToDocumentOffset(result, result.getCurrentUnitIndex())));
        readerPane.setCaretPosition(target);
        SwingUtilities.invokeLater(() -> {
            try {
                Rectangle rect = readerPane.modelToView2D(target).getBounds();
                int centerY = Math.max(0, rect.y - Math.max(0, readerScrollPane.getViewport().getHeight() / 2));
                readerPane.scrollRectToVisible(new Rectangle(0, centerY, 1, readerScrollPane.getViewport().getHeight()));
            } catch (BadLocationException ignored) {
                // The caret fallback above is enough if model lookup fails.
            }
        });
    }

    private int unitToDocumentOffset(MatchResult result, int unitIndex) {
        int offset = 0;
        for (int index = 0; index < result.getUnits().size() && index < unitIndex; index += 1) {
            offset += result.getUnits().get(index).getText().length();
        }
        return offset;
    }

    private String visibleToken(String value) {
        return value.replace("\n", "\\n").replace("\t", "\\t");
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(value, max));
    }

    private Color mix(Color foreground, Color background, double foregroundWeight) {
        if (foreground == null) {
            foreground = Color.WHITE;
        }
        if (background == null) {
            background = Color.BLACK;
        }
        double backgroundWeight = 1.0 - foregroundWeight;
        return new Color(
            clamp((int) Math.round(foreground.getRed() * foregroundWeight + background.getRed() * backgroundWeight), 0, 255),
            clamp((int) Math.round(foreground.getGreen() * foregroundWeight + background.getGreen() * backgroundWeight), 0, 255),
            clamp((int) Math.round(foreground.getBlue() * foregroundWeight + background.getBlue() * backgroundWeight), 0, 255)
        );
    }

    private record FollowSession(Document document, RangeMarker startMarker) {}
}
