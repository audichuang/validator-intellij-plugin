package com.example.validator.plugin.navigation;

import com.example.validator.plugin.utils.PsiUtils;
import com.example.validator.plugin.utils.ValidationAnalyzer;
import com.intellij.codeInsight.navigation.actions.GotoDeclarationHandler;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.editor.Editor;
import com.intellij.psi.*;
import com.intellij.psi.util.PsiTreeUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Handles Ctrl+B/Cmd+B navigation from DTO fields to their corresponding entity fields.
 * Supports multiple navigation targets when a field maps to multiple sources.
 */
public class ValidationGotoDeclarationHandler implements GotoDeclarationHandler {

    private static final String INHERIT_VALIDATION = "com.example.validator.framework.annotation.InheritValidation";

    @Override
    public PsiElement @Nullable [] getGotoDeclarationTargets(@Nullable PsiElement sourceElement,
                                                             int offset,
                                                             Editor editor) {
        if (sourceElement == null) {
            return null;
        }

        // Find the field being clicked
        PsiField field = findFieldAtOffset(sourceElement);
        if (field == null) {
            return null;
        }

        // Check if this is a DTO field with validation inheritance
        PsiClass containingClass = field.getContainingClass();
        if (containingClass == null || !PsiUtils.hasAnnotation(containingClass, INHERIT_VALIDATION)) {
            return null;
        }

        // Analyze the DTO to find navigation targets
        List<PsiElement> targets = findNavigationTargets(field, containingClass);

        if (targets.isEmpty()) {
            return null;
        }

        return targets.toArray(PsiElement.EMPTY_ARRAY);
    }

    @Override
    public @Nullable String getActionText(@NotNull DataContext context) {
        return "Navigate to Entity Field";
    }

    private @Nullable PsiField findFieldAtOffset(@NotNull PsiElement element) {
        // Try different ways to find the field

        // Direct field reference
        if (element instanceof PsiField) {
            return (PsiField) element;
        }

        // Field identifier
        if (element instanceof PsiIdentifier) {
            PsiElement parent = element.getParent();
            if (parent instanceof PsiField) {
                return (PsiField) parent;
            }
            // Also check for field reference in expressions
            if (parent instanceof PsiReferenceExpression) {
                PsiElement resolved = ((PsiReferenceExpression) parent).resolve();
                if (resolved instanceof PsiField) {
                    return (PsiField) resolved;
                }
            }
        }

        // Field reference in expression
        if (element instanceof PsiReferenceExpression) {
            PsiElement resolved = ((PsiReferenceExpression) element).resolve();
            if (resolved instanceof PsiField) {
                return (PsiField) resolved;
            }
        }

        // Try to find field in the tree
        return PsiTreeUtil.getParentOfType(element, PsiField.class);
    }

    private @NotNull List<PsiElement> findNavigationTargets(@NotNull PsiField dtoField,
                                                            @NotNull PsiClass dtoClass) {
        List<PsiElement> targets = new ArrayList<>();

        // Use cached analysis
        ValidationAnalyzer.DtoValidationInfo dtoInfo = ValidationAnalyzer.analyzeDtoClassCached(dtoClass);
        if (dtoInfo == null) {
            return targets;
        }

        // Find validation info for this specific field
        ValidationAnalyzer.FieldValidationInfo fieldInfo = dtoInfo.getFieldInfos().stream()
                .filter(info -> info.getDtoField().equals(dtoField))
                .findFirst()
                .orElse(null);

        if (fieldInfo == null) {
            return targets;
        }

        // Primary target: the mapped entity field
        if (fieldInfo.getEntityField() != null) {
            targets.add(fieldInfo.getEntityField());
        }

        // Additional targets: if there are multiple potential mappings
        // This could happen in complex inheritance scenarios
        // For now, we only add the primary target, but this is where
        // we could add support for multiple inheritance sources

        // Future enhancement: Add interface fields, parent class fields, etc.

        return targets;
    }
}