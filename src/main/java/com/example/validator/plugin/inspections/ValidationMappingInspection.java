package com.example.validator.plugin.inspections;

import com.example.validator.plugin.utils.PsiUtils;
import com.example.validator.plugin.utils.ValidationAnalyzer;
import com.intellij.codeInspection.AbstractBaseJavaLocalInspectionTool;
import com.intellij.codeInspection.ProblemHighlightType;
import com.intellij.codeInspection.ProblemsHolder;
import com.intellij.psi.*;
import org.jetbrains.annotations.NotNull;

/**
 * Inspection for validation mapping issues.
 * Detects potential problems in @InheritValidation and @FieldEntity usage.
 */
public class ValidationMappingInspection extends AbstractBaseJavaLocalInspectionTool {

    private static final String INHERIT_VALIDATION = "com.example.validator.framework.annotation.InheritValidation";
    private static final String FIELD_ENTITY = "com.example.validator.framework.annotation.FieldEntity";

    @Override
    public @NotNull String getShortName() {
        return "ValidationMapping";
    }

    @Override
    public @NotNull String getDisplayName() {
        return "Validation mapping issues";
    }

    @Override
    public @NotNull String getGroupDisplayName() {
        return "Validation Inheritance";
    }

    @Override
    public boolean isEnabledByDefault() {
        return true;
    }

    @NotNull
    @Override
    public PsiElementVisitor buildVisitor(@NotNull ProblemsHolder holder, boolean isOnTheFly) {
        return new JavaElementVisitor() {
            @Override
            public void visitClass(PsiClass aClass) {
                super.visitClass(aClass);
                checkInheritValidation(aClass, holder);
            }

            @Override
            public void visitField(PsiField field) {
                super.visitField(field);
                checkFieldEntity(field, holder);
            }
        };
    }

    private void checkInheritValidation(@NotNull PsiClass psiClass, @NotNull ProblemsHolder holder) {
        PsiAnnotation annotation = psiClass.getAnnotation(INHERIT_VALIDATION);
        if (annotation == null) {
            return;
        }

        // Check if entity class exists
        PsiClass entityClass = PsiUtils.getAnnotationClassValue(annotation, "entity");
        if (entityClass == null) {
            PsiAnnotationMemberValue entityValue = annotation.findAttributeValue("entity");
            if (entityValue != null) {
                holder.registerProblem(
                        entityValue,
                        "Cannot resolve entity class",
                        ProblemHighlightType.ERROR
                );
            }
            return;
        }

        // Check for potential issues
        if (psiClass.equals(entityClass)) {
            PsiAnnotationMemberValue entityValue = annotation.findAttributeValue("entity");
            if (entityValue != null) {
                holder.registerProblem(
                        entityValue,
                        "DTO inherits validation from itself",
                        ProblemHighlightType.WARNING
                );
            }
        }

        // Check if there are any fields to inherit
        ValidationAnalyzer analyzer = new ValidationAnalyzer(psiClass.getProject());
        ValidationAnalyzer.DtoValidationInfo info = analyzer.analyzeDtoClass(psiClass);

        if (info != null && info.getFieldInfos().isEmpty()) {
            PsiIdentifier nameIdentifier = psiClass.getNameIdentifier();
            if (nameIdentifier != null) {
                holder.registerProblem(
                        nameIdentifier,
                        "No fields found for validation inheritance",
                        ProblemHighlightType.WEAK_WARNING
                );
            }
        }
    }

    private void checkFieldEntity(@NotNull PsiField field, @NotNull ProblemsHolder holder) {
        PsiAnnotation annotation = field.getAnnotation(FIELD_ENTITY);
        if (annotation == null) {
            return;
        }

        // Check if field is in a class with @InheritValidation
        PsiClass containingClass = field.getContainingClass();
        if (containingClass == null || !PsiUtils.hasAnnotation(containingClass, INHERIT_VALIDATION)) {
            holder.registerProblem(
                    annotation,
                    "@FieldEntity can only be used in classes with @InheritValidation",
                    ProblemHighlightType.ERROR
            );
        }
    }
}