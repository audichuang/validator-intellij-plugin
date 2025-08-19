package com.example.validator.plugin.providers;

import com.example.validator.plugin.utils.ValidationAnalyzer;
import com.intellij.codeInsight.hint.HintManager;
import com.intellij.codeInsight.hint.HintManagerImpl;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.editor.event.EditorMouseEvent;
import com.intellij.openapi.editor.event.EditorMouseEventArea;
import com.intellij.openapi.editor.event.EditorMouseMotionListener;
import com.intellij.openapi.project.Project;
import com.intellij.psi.*;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.ui.LightweightHint;
import org.jetbrains.annotations.NotNull;

import javax.swing.*;
import java.awt.*;

/**
 * Provides quick hints for validation information on mouse hover.
 * This supplements the LineMarkerProvider with faster tooltip display.
 */
public class ValidationHintProvider implements EditorMouseMotionListener {

    private static final String INHERIT_VALIDATION = "com.example.validator.framework.annotation.InheritValidation";
    private static final int HINT_DELAY_MS = 200; // Fast hint display

    private final Project project;
    private final Editor editor;
    private LightweightHint currentHint;
    private Point lastMousePosition;
    private Timer hintTimer;

    public ValidationHintProvider(@NotNull Project project, @NotNull Editor editor) {
        this.project = project;
        this.editor = editor;
        this.hintTimer = new Timer(HINT_DELAY_MS, e -> showHintAtLastPosition());
    }

    @Override
    public void mouseMoved(@NotNull EditorMouseEvent e) {
        if (e.getArea() != EditorMouseEventArea.EDITING_AREA) {
            hideCurrentHint();
            return;
        }

        lastMousePosition = e.getMouseEvent().getPoint();

        // Reset timer on mouse move
        hintTimer.stop();
        hideCurrentHint();

        // Start timer for new position
        hintTimer.setRepeats(false);
        hintTimer.start();
    }

    private void showHintAtLastPosition() {
        if (lastMousePosition == null || editor.isDisposed()) {
            return;
        }

        // Get PSI element at mouse position
        int offset = editor.logicalPositionToOffset(editor.xyToLogicalPosition(lastMousePosition));
        PsiFile psiFile = PsiDocumentManager.getInstance(project).getPsiFile(editor.getDocument());
        if (psiFile == null) {
            return;
        }

        PsiElement element = psiFile.findElementAt(offset);
        if (element == null) {
            return;
        }

        // Check if we're on a field with validation
        PsiField field = PsiTreeUtil.getParentOfType(element, PsiField.class);
        if (field == null) {
            return;
        }

        // Check if field is in a class with @InheritValidation
        PsiClass containingClass = field.getContainingClass();
        if (containingClass == null || containingClass.getAnnotation(INHERIT_VALIDATION) == null) {
            return;
        }

        // Analyze validation info
        ValidationAnalyzer.DtoValidationInfo dtoInfo = ValidationAnalyzer.analyzeDtoClassCached(containingClass);
        if (dtoInfo == null) {
            return;
        }

        // Find validation info for this field
        ValidationAnalyzer.FieldValidationInfo fieldInfo = dtoInfo.getFieldInfos().stream()
                .filter(info -> info.getDtoField().equals(field))
                .findFirst()
                .orElse(null);

        if (fieldInfo == null) {
            return;
        }

        // Create and show hint
        String hintText = createQuickHintText(fieldInfo);
        if (hintText != null && !hintText.isEmpty()) {
            showHint(hintText);
        }
    }

    private String createQuickHintText(@NotNull ValidationAnalyzer.FieldValidationInfo fieldInfo) {
        StringBuilder sb = new StringBuilder();

        if (fieldInfo.hasError()) {
            sb.append("❌ ").append(fieldInfo.getError());
        } else if (fieldInfo.isDtoOnlyField()) {
            sb.append("ℹ️ DTO-only field");
            if (!fieldInfo.getDtoValidations().isEmpty()) {
                sb.append(" (").append(fieldInfo.getDtoValidations().size()).append(" validations)");
            }
        } else if (fieldInfo.hasInheritedValidations()) {
            sb.append("✅ Inherits ").append(fieldInfo.getInheritedValidations().size()).append(" validations");
            if (fieldInfo.hasOverriddenValidations()) {
                sb.append(", overrides ").append(fieldInfo.getOverriddenValidations().size());
            }
        } else if (fieldInfo.hasWarning()) {
            sb.append("⚠️ ").append(fieldInfo.getWarning());
        }

        return sb.toString();
    }

    private void showHint(@NotNull String text) {
        if (editor.isDisposed() || lastMousePosition == null) {
            return;
        }

        JLabel label = new JLabel(text);
        label.setBorder(BorderFactory.createEmptyBorder(2, 5, 2, 5));

        currentHint = new LightweightHint(label);

        Point hintPosition = new Point(lastMousePosition);
        hintPosition.y += 20; // Show below cursor

        HintManagerImpl.getInstanceImpl().showEditorHint(
                currentHint,
                editor,
                hintPosition,
                HintManager.HIDE_BY_ANY_KEY | HintManager.HIDE_BY_TEXT_CHANGE | HintManager.HIDE_BY_SCROLLING,
                0,
                false
        );
    }

    private void hideCurrentHint() {
        if (currentHint != null && currentHint.isVisible()) {
            currentHint.hide();
            currentHint = null;
        }
    }

    public void dispose() {
        hideCurrentHint();
        if (hintTimer != null) {
            hintTimer.stop();
            hintTimer = null;
        }
    }
}