package com.codex.codefollowfocus;

import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import com.intellij.ui.content.Content;
import com.intellij.ui.content.ContentFactory;
import org.jetbrains.annotations.NotNull;

public final class CodeFollowFocusToolWindowFactory implements ToolWindowFactory, DumbAware {
    @Override
    public void createToolWindowContent(@NotNull Project project, @NotNull ToolWindow toolWindow) {
        CodeFollowFocusToolWindow panel = new CodeFollowFocusToolWindow(project);
        Content content = ContentFactory.getInstance().createContent(panel.getComponent(), "", false);
        content.setPreferredFocusableComponent(panel.getPreferredFocusableComponent());
        toolWindow.getContentManager().addContent(content);
    }
}
