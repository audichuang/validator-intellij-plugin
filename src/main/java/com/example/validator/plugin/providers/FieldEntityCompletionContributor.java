package com.example.validator.plugin.providers;

import com.example.validator.plugin.utils.PsiUtils;
import com.intellij.codeInsight.completion.*;
import com.intellij.codeInsight.lookup.LookupElementBuilder;
import com.intellij.icons.AllIcons;
import com.intellij.patterns.PlatformPatterns;
import com.intellij.psi.*;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.util.ProcessingContext;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;

/**
 * Provides code completion for @FieldEntity annotation field parameter.
 * Suggests available field names from the target entity class.
 */
public class FieldEntityCompletionContributor extends CompletionContributor {

    private static final String FIELD_ENTITY = "com.example.validator.framework.annotation.FieldEntity";
    private static final String INHERIT_VALIDATION = "com.example.validator.framework.annotation.InheritValidation";

    public FieldEntityCompletionContributor() {
        // Pattern for @FieldEntity(field = "...")
        extend(CompletionType.BASIC,
                PlatformPatterns.psiElement(PsiJavaToken.class)
                        .withParent(PlatformPatterns.psiElement(PsiLiteralExpression.class)
                                .withParent(PlatformPatterns.psiElement(PsiNameValuePair.class)
                                        .withName("field"))),
                new FieldEntityCompletionProvider()
        );

        // Pattern for @FieldEntity(field = "|") where | is cursor position
        extend(CompletionType.BASIC,
                PlatformPatterns.psiElement()
                        .inside(PsiLiteralExpression.class)
                        .withParent(PlatformPatterns.psiElement(PsiNameValuePair.class)
                                .withName("field")),
                new FieldEntityCompletionProvider()
        );
    }

    private static class FieldEntityCompletionProvider extends CompletionProvider<CompletionParameters> {

        @Override
        protected void addCompletions(@NotNull CompletionParameters parameters,
                                      @NotNull ProcessingContext context,
                                      @NotNull CompletionResultSet result) {
            PsiElement position = parameters.getPosition();

            // Find the @FieldEntity annotation
            PsiAnnotation fieldEntityAnnotation = PsiTreeUtil.getParentOfType(position, PsiAnnotation.class);
            if (fieldEntityAnnotation == null || !FIELD_ENTITY.equals(fieldEntityAnnotation.getQualifiedName())) {
                return;
            }

            // Get the target entity class
            PsiClass targetEntity = getTargetEntityClass(fieldEntityAnnotation);
            if (targetEntity == null) {
                return;
            }

            // Get the DTO field for type matching
            PsiField dtoField = getAnnotatedField(fieldEntityAnnotation);

            // Add completions for all entity fields
            for (PsiField entityField : targetEntity.getAllFields()) {
                if (shouldSkipField(entityField)) {
                    continue;
                }

                String fieldName = entityField.getName();
                if (fieldName == null) {
                    continue;
                }

                // Create lookup element with additional information
                LookupElementBuilder element = createLookupElement(entityField, dtoField);
                result.addElement(element);
            }

            // Stop other contributors from adding generic completions
            result.stopHere();
        }

        @NotNull
        private LookupElementBuilder createLookupElement(@NotNull PsiField entityField, @Nullable PsiField dtoField) {
            String fieldName = entityField.getName();
            PsiType fieldType = entityField.getType();

            // Basic lookup element
            LookupElementBuilder element = LookupElementBuilder.create(fieldName)
                    .withIcon(getFieldIcon(entityField))
                    .withTypeText(fieldType.getPresentableText())
                    .withTailText(" (" + entityField.getContainingClass().getName() + ")", true);

            // Add type compatibility indicator
            if (dtoField != null) {
                boolean compatible = PsiUtils.areTypesCompatible(dtoField.getType(), fieldType);
                if (!compatible) {
                    element = element.withStrikeoutness(true)
                            .withTailText(" [Type mismatch]", true)
                            .withItemTextForeground(com.intellij.ui.JBColor.RED);
                } else {
                    element = element.bold();
                }
            }

            // Add validation annotations as type text
            String validationInfo = getValidationInfo(entityField);
            if (!validationInfo.isEmpty()) {
                element = element.withTypeText(fieldType.getPresentableText() + " " + validationInfo);
            }

            // Add insertion handler for proper formatting
            element = element.withInsertHandler((insertionContext, item) -> {
                // Auto-add quotes if needed
                PsiElement element1 = insertionContext.getFile().findElementAt(insertionContext.getStartOffset());
                if (element1 != null) {
                    PsiElement parent = element1.getParent();
                    if (parent instanceof PsiLiteralExpression) {
                        // Already in a string literal, no need to add quotes
                        return;
                    }
                }
            });

            return element;
        }

        @NotNull
        private Icon getFieldIcon(@NotNull PsiField field) {
            PsiModifierList modifierList = field.getModifierList();
            if (modifierList != null) {
                if (modifierList.hasModifierProperty(PsiModifier.PRIVATE)) {
                    return AllIcons.Nodes.C_private;
                } else if (modifierList.hasModifierProperty(PsiModifier.PROTECTED)) {
                    return AllIcons.Nodes.C_protected;
                } else if (modifierList.hasModifierProperty(PsiModifier.PUBLIC)) {
                    return AllIcons.Nodes.C_public;
                }
            }
            return AllIcons.Nodes.Field;
        }

        @NotNull
        private String getValidationInfo(@NotNull PsiField field) {
            StringBuilder sb = new StringBuilder();
            PsiAnnotation[] annotations = field.getAnnotations();

            for (PsiAnnotation annotation : annotations) {
                String qualifiedName = annotation.getQualifiedName();
                if (qualifiedName != null && isValidationAnnotation(qualifiedName)) {
                    if (sb.length() > 0) {
                        sb.append(", ");
                    }
                    sb.append("@").append(getSimpleName(qualifiedName));
                }
            }

            return sb.length() > 0 ? "[" + sb.toString() + "]" : "";
        }

        private boolean isValidationAnnotation(@NotNull String qualifiedName) {
            return qualifiedName.startsWith("jakarta.validation.constraints.") ||
                    qualifiedName.startsWith("javax.validation.constraints.");
        }

        @NotNull
        private String getSimpleName(@NotNull String qualifiedName) {
            int lastDot = qualifiedName.lastIndexOf('.');
            return lastDot >= 0 ? qualifiedName.substring(lastDot + 1) : qualifiedName;
        }

        @Nullable
        private PsiClass getTargetEntityClass(@NotNull PsiAnnotation fieldEntityAnnotation) {
            // First try to get explicit entity from @FieldEntity
            PsiClass entityClass = PsiUtils.getAnnotationClassValue(fieldEntityAnnotation, "value");

            // If not specified or void, get from @InheritValidation
            if (entityClass == null || "java.lang.Void".equals(entityClass.getQualifiedName())) {
                PsiField field = getAnnotatedField(fieldEntityAnnotation);
                if (field != null) {
                    PsiClass dtoClass = field.getContainingClass();
                    if (dtoClass != null) {
                        PsiAnnotation inheritAnnotation = dtoClass.getAnnotation(INHERIT_VALIDATION);
                        if (inheritAnnotation != null) {
                            entityClass = PsiUtils.getAnnotationClassValue(inheritAnnotation, "entity");
                        }
                    }
                }
            }

            return entityClass;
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

        private boolean shouldSkipField(@NotNull PsiField field) {
            PsiModifierList modifierList = field.getModifierList();
            if (modifierList == null) return false;

            return modifierList.hasModifierProperty(PsiModifier.STATIC) ||
                    modifierList.hasModifierProperty(PsiModifier.FINAL) ||
                    modifierList.hasModifierProperty(PsiModifier.TRANSIENT) ||
                    field.getName() != null && field.getName().startsWith("$");
        }
    }
}