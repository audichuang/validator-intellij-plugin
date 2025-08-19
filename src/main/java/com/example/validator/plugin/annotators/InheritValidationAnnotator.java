package com.example.validator.plugin.annotators;

import com.example.validator.plugin.utils.PsiUtils;
import com.intellij.codeInspection.ProblemHighlightType;
import com.intellij.lang.annotation.AnnotationHolder;
import com.intellij.lang.annotation.Annotator;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.psi.PsiAnnotation;
import com.intellij.psi.PsiAnnotationMemberValue;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;

/**
 * Annotator for @InheritValidation annotation.
 * Validates:
 * - Entity class exists and is accessible
 * - Entity class is a valid JPA entity or POJO
 * - No circular inheritance
 */
public class InheritValidationAnnotator implements Annotator {

    private static final String INHERIT_VALIDATION = "com.example.validator.framework.annotation.InheritValidation";

    @Override
    public void annotate(@NotNull PsiElement element, @NotNull AnnotationHolder holder) {
        if (!(element instanceof PsiAnnotation)) {
            return;
        }

        PsiAnnotation annotation = (PsiAnnotation) element;
        if (!INHERIT_VALIDATION.equals(annotation.getQualifiedName())) {
            return;
        }

        validateInheritValidationAnnotation(annotation, holder);
    }

    private void validateInheritValidationAnnotation(@NotNull PsiAnnotation annotation,
                                                     @NotNull AnnotationHolder holder) {
        // Get entity class value
        PsiAnnotationMemberValue entityValue = annotation.findAttributeValue("entity");
        if (entityValue == null) {
            return;
        }

        // Check if entity class can be resolved
        PsiClass entityClass = PsiUtils.getAnnotationClassValue(annotation, "entity");
        if (entityClass == null) {
            holder.newAnnotation(HighlightSeverity.ERROR, "Cannot resolve entity class")
                    .range(entityValue.getTextRange())
                    .highlightType(ProblemHighlightType.LIKE_UNKNOWN_SYMBOL)
                    .create();
            return;
        }

        // Get the DTO class being annotated
        PsiClass dtoClass = PsiUtils.getContainingClass(annotation);
        if (dtoClass == null) {
            return;
        }

        // Check for circular inheritance
        if (checkCircularInheritance(dtoClass, entityClass)) {
            holder.newAnnotation(HighlightSeverity.ERROR,
                            "Circular validation inheritance detected")
                    .range(entityValue.getTextRange())
                    .highlightType(ProblemHighlightType.ERROR)
                    .create();
            return;
        }

        // Check if entity is the same as DTO
        if (dtoClass.equals(entityClass)) {
            holder.newAnnotation(HighlightSeverity.WARNING,
                            "DTO should not inherit validation from itself")
                    .range(entityValue.getTextRange())
                    .highlightType(ProblemHighlightType.WARNING)
                    .create();
            return;
        }

        // Provide information annotation about entity
        if (isJpaEntity(entityClass)) {
            holder.newAnnotation(HighlightSeverity.INFORMATION,
                            "Inheriting validation from JPA entity: " + entityClass.getName())
                    .range(entityValue.getTextRange())
                    // 不要設置 textAttributes，使用預設值
                    .create();
        } else {
            holder.newAnnotation(HighlightSeverity.WEAK_WARNING,
                            "Entity class is not annotated with @Entity. Validation inheritance will still work.")
                    .range(entityValue.getTextRange())
                    .highlightType(ProblemHighlightType.WEAK_WARNING)
                    .create();
        }
    }

    private boolean checkCircularInheritance(@NotNull PsiClass dtoClass, @NotNull PsiClass entityClass) {
        // Check if entity also has @InheritValidation pointing back to DTO
        PsiAnnotation entityInheritAnnotation = entityClass.getAnnotation(INHERIT_VALIDATION);
        if (entityInheritAnnotation != null) {
            PsiClass entityTargetClass = PsiUtils.getAnnotationClassValue(entityInheritAnnotation, "entity");
            if (dtoClass.equals(entityTargetClass)) {
                return true;  // Circular inheritance detected
            }

            // Check for deeper circular references (A -> B -> C -> A)
            if (entityTargetClass != null) {
                return checkCircularInheritanceRecursive(dtoClass, entityTargetClass, 0);
            }
        }

        return false;
    }

    private boolean checkCircularInheritanceRecursive(@NotNull PsiClass originalClass,
                                                      @NotNull PsiClass currentClass,
                                                      int depth) {
        // Prevent infinite recursion
        if (depth > 10) {
            return false;
        }

        if (originalClass.equals(currentClass)) {
            return true;  // Circular reference found
        }

        PsiAnnotation annotation = currentClass.getAnnotation(INHERIT_VALIDATION);
        if (annotation != null) {
            PsiClass targetClass = PsiUtils.getAnnotationClassValue(annotation, "entity");
            if (targetClass != null) {
                return checkCircularInheritanceRecursive(originalClass, targetClass, depth + 1);
            }
        }

        return false;
    }

    private boolean isJpaEntity(@NotNull PsiClass psiClass) {
        // Check for JPA @Entity annotation
        return psiClass.getAnnotation("javax.persistence.Entity") != null ||
                psiClass.getAnnotation("jakarta.persistence.Entity") != null;
    }
}