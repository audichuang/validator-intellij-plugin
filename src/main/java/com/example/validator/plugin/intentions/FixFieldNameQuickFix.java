package com.example.validator.plugin.intentions;

import com.intellij.codeInsight.intention.PsiElementBaseIntentionAction;
import com.intellij.codeInspection.LocalQuickFix;
import com.intellij.codeInspection.ProblemDescriptor;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.psi.*;
import com.intellij.util.IncorrectOperationException;
import org.jetbrains.annotations.NotNull;

/**
 * Quick fix to correct a field name in @FieldEntity annotation.
 */
public class FixFieldNameQuickFix extends PsiElementBaseIntentionAction implements LocalQuickFix {

    private final String correctFieldName;

    public FixFieldNameQuickFix(@NotNull String correctFieldName) {
        this.correctFieldName = correctFieldName;
    }

    @Override
    @NotNull
    public String getText() {
        return "Change to '" + correctFieldName + "'";
    }

    @Override
    @NotNull
    public String getFamilyName() {
        return "Fix field name in @FieldEntity";
    }

    @Override
    public void invoke(@NotNull Project project, Editor editor, @NotNull PsiElement element)
            throws IncorrectOperationException {
        if (element instanceof PsiLiteralExpression) {
            PsiLiteralExpression literal = (PsiLiteralExpression) element;

            // Create new literal with correct field name
            PsiElementFactory factory = JavaPsiFacade.getInstance(project).getElementFactory();
            PsiExpression newLiteral = factory.createExpressionFromText("\"" + correctFieldName + "\"", null);

            // Replace the old literal
            literal.replace(newLiteral);
        }
    }

    @Override
    public boolean isAvailable(@NotNull Project project, Editor editor, @NotNull PsiElement element) {
        return element instanceof PsiLiteralExpression && element.isValid();
    }

    @Override
    public void applyFix(@NotNull Project project, @NotNull ProblemDescriptor descriptor) {
        PsiElement element = descriptor.getPsiElement();
        if (element instanceof PsiLiteralExpression) {
            invoke(project, null, element);
        }
    }

    @Override
    @NotNull
    public String getName() {
        return getText();
    }

    @Override
    public boolean startInWriteAction() {
        return true;
    }
}