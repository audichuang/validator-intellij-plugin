package com.example.validator.plugin.annotators;

import com.example.validator.plugin.intentions.CreateFieldInEntityQuickFix;
import com.example.validator.plugin.intentions.FixFieldNameQuickFix;
import com.example.validator.plugin.utils.PsiUtils;
import com.intellij.codeInspection.ProblemHighlightType;
import com.intellij.lang.annotation.AnnotationHolder;
import com.intellij.lang.annotation.Annotator;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.psi.*;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Annotator for @FieldEntity annotation.
 * Provides real-time error detection for:
 * - Non-existent field names
 * - Type mismatches between DTO and entity fields
 * - Invalid entity class references
 */
public class FieldEntityAnnotator implements Annotator {

    private static final String FIELD_ENTITY = "com.example.validator.framework.annotation.FieldEntity";
    private static final String INHERIT_VALIDATION = "com.example.validator.framework.annotation.InheritValidation";

    @Override
    public void annotate(@NotNull PsiElement element, @NotNull AnnotationHolder holder) {
        if (!(element instanceof PsiAnnotation)) {
            return;
        }

        PsiAnnotation annotation = (PsiAnnotation) element;
        String qualifiedName = annotation.getQualifiedName();

        if (!FIELD_ENTITY.equals(qualifiedName)) {
            return;
        }

        // Get the field being annotated
        PsiField dtoField = getAnnotatedField(annotation);
        if (dtoField == null) {
            return;
        }

        // Get the containing class and check for @InheritValidation
        PsiClass dtoClass = dtoField.getContainingClass();
        if (dtoClass == null) {
            return;
        }

        PsiAnnotation inheritAnnotation = dtoClass.getAnnotation(INHERIT_VALIDATION);
        PsiClass defaultEntity = null;
        if (inheritAnnotation != null) {
            defaultEntity = PsiUtils.getAnnotationClassValue(inheritAnnotation, "entity");
        }

        // Validate the @FieldEntity annotation
        validateFieldEntityAnnotation(annotation, dtoField, defaultEntity, holder);
    }

    private void validateFieldEntityAnnotation(@NotNull PsiAnnotation annotation,
                                               @NotNull PsiField dtoField,
                                               @Nullable PsiClass defaultEntity,
                                               @NotNull AnnotationHolder holder) {
        // Get entity class from annotation
        PsiClass targetEntity = PsiUtils.getAnnotationClassValue(annotation, "value");

        // If no explicit entity, use default from @InheritValidation
        if (targetEntity == null || "java.lang.Void".equals(targetEntity.getQualifiedName())) {
            targetEntity = defaultEntity;
        }

        if (targetEntity == null) {
            // No entity class available
            PsiAnnotationMemberValue entityValue = annotation.findAttributeValue("value");
            if (entityValue != null && !"void.class".equals(entityValue.getText())) {
                holder.newAnnotation(HighlightSeverity.ERROR,
                                "Cannot resolve entity class")
                        .range(entityValue.getTextRange())
                        .create();
            }
            return;
        }

        // Get field name from annotation
        String targetFieldName = PsiUtils.getAnnotationStringValue(annotation, "field");
        if (targetFieldName == null || targetFieldName.isEmpty()) {
            targetFieldName = dtoField.getName();
        }

        // Validate field name
        PsiAnnotationMemberValue fieldValue = annotation.findAttributeValue("field");
        if (fieldValue instanceof PsiLiteralExpression) {
            validateFieldName(targetEntity, targetFieldName, dtoField, fieldValue, holder);
        }
    }

    private void validateFieldName(@NotNull PsiClass entity,
                                   @NotNull String fieldName,
                                   @NotNull PsiField dtoField,
                                   @NotNull PsiAnnotationMemberValue fieldValue,
                                   @NotNull AnnotationHolder holder) {
        // Find the field in entity
        PsiField entityField = entity.findFieldByName(fieldName, true);

        if (entityField == null) {
            // Field not found - create error with quick fixes
            List<String> suggestions = findSimilarFieldNames(entity, fieldName);

            String message = String.format("Field '%s' not found in entity '%s'",
                    fieldName, entity.getName());

            var builder = holder.newAnnotation(HighlightSeverity.ERROR, message)
                    .range(fieldValue.getTextRange())
                    .highlightType(ProblemHighlightType.LIKE_UNKNOWN_SYMBOL);

            // Add quick fixes for similar field names
            for (String suggestion : suggestions) {
                builder = builder.withFix(new FixFieldNameQuickFix(suggestion));
            }

            // Add quick fix to create the field in entity
            builder = builder.withFix(new CreateFieldInEntityQuickFix(entity, fieldName, dtoField.getType()));

            builder.create();
        } else {
            // Field found - check type compatibility
            validateTypeCompatibility(dtoField, entityField, fieldValue, holder);
        }
    }

    private void validateTypeCompatibility(@NotNull PsiField dtoField,
                                           @NotNull PsiField entityField,
                                           @NotNull PsiAnnotationMemberValue fieldValue,
                                           @NotNull AnnotationHolder holder) {
        PsiType dtoType = dtoField.getType();
        PsiType entityType = entityField.getType();

        if (!PsiUtils.areTypesCompatible(dtoType, entityType)) {
            String message = String.format(
                    "Type mismatch: DTO field has type '%s' but entity field has type '%s'",
                    dtoType.getPresentableText(),
                    entityType.getPresentableText()
            );

            holder.newAnnotation(HighlightSeverity.WARNING, message)
                    .range(fieldValue.getTextRange())
                    .highlightType(ProblemHighlightType.WEAK_WARNING)
                    .create();
        }
    }

    private List<String> findSimilarFieldNames(@NotNull PsiClass entity, @NotNull String fieldName) {
        List<String> suggestions = new ArrayList<>();
        String lowerFieldName = fieldName.toLowerCase();

        for (PsiField field : entity.getAllFields()) {
            String name = field.getName();
            if (name == null) continue;

            // Check for similar names
            String lowerName = name.toLowerCase();

            // Exact match (different case)
            if (lowerName.equals(lowerFieldName)) {
                suggestions.add(0, name);  // Priority suggestion
                continue;
            }

            // Contains substring
            if (lowerName.contains(lowerFieldName) || lowerFieldName.contains(lowerName)) {
                suggestions.add(name);
                continue;
            }

            // Levenshtein distance (simplified check)
            if (Math.abs(name.length() - fieldName.length()) <= 2) {
                int distance = calculateLevenshteinDistance(lowerName, lowerFieldName);
                if (distance <= 2) {
                    suggestions.add(name);
                }
            }
        }

        // Limit suggestions to top 5
        return suggestions.size() > 5 ? suggestions.subList(0, 5) : suggestions;
    }

    private int calculateLevenshteinDistance(String s1, String s2) {
        int[][] dp = new int[s1.length() + 1][s2.length() + 1];

        for (int i = 0; i <= s1.length(); i++) {
            dp[i][0] = i;
        }

        for (int j = 0; j <= s2.length(); j++) {
            dp[0][j] = j;
        }

        for (int i = 1; i <= s1.length(); i++) {
            for (int j = 1; j <= s2.length(); j++) {
                int cost = s1.charAt(i - 1) == s2.charAt(j - 1) ? 0 : 1;
                dp[i][j] = Math.min(Math.min(
                                dp[i - 1][j] + 1,      // deletion
                                dp[i][j - 1] + 1),     // insertion
                        dp[i - 1][j - 1] + cost // substitution
                );
            }
        }

        return dp[s1.length()][s2.length()];
    }

    @Nullable
    private PsiField getAnnotatedField(@NotNull PsiAnnotation annotation) {
        PsiElement parent = annotation.getParent();
        if (parent instanceof PsiModifierList) {
            PsiElement grandParent = parent.getParent();
            if (grandParent instanceof PsiField) {
                return (PsiField) grandParent;
            }
        }
        return null;
    }
}