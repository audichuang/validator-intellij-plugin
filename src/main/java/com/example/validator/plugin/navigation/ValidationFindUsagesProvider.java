package com.example.validator.plugin.navigation;

import com.example.validator.plugin.utils.PsiUtils;
import com.intellij.lang.cacheBuilder.WordsScanner;
import com.intellij.lang.findUsages.FindUsagesProvider;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiField;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Provides custom "Find Usages" functionality for entity fields.
 * Finds all DTO fields that inherit validations from the entity field.
 */
public class ValidationFindUsagesProvider implements FindUsagesProvider {

    private static final String INHERIT_VALIDATION = "com.example.validator.framework.annotation.InheritValidation";

    @Override
    public @Nullable WordsScanner getWordsScanner() {
        // Return null to use default scanner
        return null;
    }

    @Override
    public boolean canFindUsagesFor(@NotNull PsiElement psiElement) {
        // We can find usages for entity fields
        if (psiElement instanceof PsiField) {
            PsiField field = (PsiField) psiElement;
            PsiClass containingClass = field.getContainingClass();

            // Check if this is an entity field (typically in JPA entities)
            if (containingClass != null) {
                // Check if this class is used as an entity by any DTOs
                return isEntityClass(containingClass);
            }
        }
        return false;
    }

    @Override
    public @Nullable String getHelpId(@NotNull PsiElement psiElement) {
        return "validation.findUsages";
    }

    @Override
    public @NotNull String getType(@NotNull PsiElement element) {
        if (element instanceof PsiField) {
            return "entity field";
        }
        return "";
    }

    @Override
    public @NotNull String getDescriptiveName(@NotNull PsiElement element) {
        if (element instanceof PsiField) {
            PsiField field = (PsiField) element;
            PsiClass containingClass = field.getContainingClass();
            if (containingClass != null) {
                return containingClass.getName() + "." + field.getName();
            }
            return field.getName();
        }
        return "";
    }

    @Override
    public @NotNull String getNodeText(@NotNull PsiElement element, boolean useFullName) {
        if (element instanceof PsiField) {
            PsiField field = (PsiField) element;
            if (useFullName) {
                PsiClass containingClass = field.getContainingClass();
                if (containingClass != null) {
                    String className = containingClass.getQualifiedName();
                    if (className != null) {
                        return className + "." + field.getName();
                    }
                }
            }
            return field.getName();
        }
        return "";
    }

    /**
     * Check if a class is used as an entity by any DTOs with @InheritValidation
     */
    private boolean isEntityClass(@NotNull PsiClass clazz) {
        // Check if this class has JPA annotations (common for entities)
        if (PsiUtils.hasAnnotation(clazz, "javax.persistence.Entity") ||
                PsiUtils.hasAnnotation(clazz, "jakarta.persistence.Entity")) {
            return true;
        }

        // If it looks like an entity, consider it valid for finding usages

        return false;
    }
}