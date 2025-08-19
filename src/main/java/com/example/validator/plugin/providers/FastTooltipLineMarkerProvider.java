package com.example.validator.plugin.providers;

import com.example.validator.plugin.icons.ValidationIcons;
import com.example.validator.plugin.utils.PsiUtils;
import com.example.validator.plugin.utils.ValidationAnalyzer;
import com.intellij.codeInsight.daemon.LineMarkerInfo;
import com.intellij.codeInsight.daemon.LineMarkerProvider;
import com.intellij.openapi.editor.markup.GutterIconRenderer;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiField;
import com.intellij.psi.PsiIdentifier;
import com.intellij.util.Function;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;

/**
 * Alternative LineMarkerProvider with faster tooltip display.
 * Uses LineMarkerInfo directly instead of RelatedItemLineMarkerInfo.
 */
public class FastTooltipLineMarkerProvider implements LineMarkerProvider {

    private static final String INHERIT_VALIDATION = "com.example.validator.framework.annotation.InheritValidation";

    @Override
    @Nullable
    public LineMarkerInfo<?> getLineMarkerInfo(@NotNull PsiElement element) {
        // Only process PsiIdentifier elements (field names)
        if (!(element instanceof PsiIdentifier)) {
            return null;
        }

        PsiElement parent = element.getParent();

        // Check if this is a field identifier
        if (!(parent instanceof PsiField)) {
            return null;
        }

        PsiField field = (PsiField) parent;

        // Check if field is in a class with @InheritValidation
        PsiClass containingClass = field.getContainingClass();
        if (containingClass == null || !PsiUtils.hasAnnotation(containingClass, INHERIT_VALIDATION)) {
            return null;
        }

        // Skip non-validatable fields
        if (!PsiUtils.isValidatableField(field)) {
            return null;
        }

        // Analyze the field for validation inheritance (using static cached version)
        ValidationAnalyzer.DtoValidationInfo dtoInfo = ValidationAnalyzer.analyzeDtoClassCached(containingClass);

        if (dtoInfo == null) {
            return null;
        }

        // Find validation info for this specific field
        ValidationAnalyzer.FieldValidationInfo fieldInfo = dtoInfo.getFieldInfos().stream()
                .filter(info -> info.getDtoField().equals(field))
                .findFirst()
                .orElse(null);

        if (fieldInfo == null) {
            return null;
        }

        // Create line marker based on validation status
        return createFastLineMarker(element, fieldInfo, dtoInfo);
    }

    @Nullable
    private LineMarkerInfo<PsiElement> createFastLineMarker(@NotNull PsiElement element,
                                                            @NotNull ValidationAnalyzer.FieldValidationInfo fieldInfo,
                                                            @NotNull ValidationAnalyzer.DtoValidationInfo dtoInfo) {
        // Determine icon based on validation status
        Icon icon = getIcon(fieldInfo);
        if (icon == null) {
            return null;
        }

        // Create tooltip function with immediate display
        Function<PsiElement, String> tooltipProvider = e -> createTooltipText(fieldInfo);

        return new LineMarkerInfo<PsiElement>(
                element,
                element.getTextRange(),
                icon,
                tooltipProvider,
                (e, elt) -> navigateToEntity(fieldInfo),
                GutterIconRenderer.Alignment.LEFT,
                () -> "Validation Status"
        );
    }

    @Nullable
    private Icon getIcon(@NotNull ValidationAnalyzer.FieldValidationInfo fieldInfo) {
        if (fieldInfo.hasError()) {
            return ValidationIcons.ERROR_ICON;
        } else if (fieldInfo.isDtoOnlyField()) {
            if (!fieldInfo.getDtoValidations().isEmpty()) {
                return ValidationIcons.INFO_ICON;
            } else {
                return null; // No icon for DTO-only fields without validations
            }
        } else if (fieldInfo.hasOverriddenValidations()) {
            return ValidationIcons.OVERRIDE_ICON;
        } else if (fieldInfo.hasInheritedValidations()) {
            return ValidationIcons.INHERIT_ICON;
        } else if (fieldInfo.hasWarning()) {
            return ValidationIcons.WARNING_ICON;
        } else {
            return null;
        }
    }

    @NotNull
    private String createTooltipText(@NotNull ValidationAnalyzer.FieldValidationInfo fieldInfo) {
        if (fieldInfo.hasError()) {
            return "❌ " + fieldInfo.getError();
        } else if (fieldInfo.isDtoOnlyField()) {
            StringBuilder sb = new StringBuilder("ℹ️ DTO-only field");
            if (!fieldInfo.getDtoValidations().isEmpty()) {
                sb.append("\n");
                for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getDtoValidations()) {
                    sb.append("  • ").append(validation.getDisplayText(true)).append("\n");
                }
            }
            return sb.toString();
        } else if (fieldInfo.hasOverriddenValidations()) {
            StringBuilder sb = new StringBuilder("⚠️ Overridden validations\n");
            if (fieldInfo.getTargetEntity() != null && fieldInfo.getEntityField() != null) {
                sb.append("From: ").append(fieldInfo.getTargetEntity().getName())
                        .append(".").append(fieldInfo.getEntityField().getName()).append("\n\n");
            }

            sb.append("Overridden:\n");
            for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getOverriddenValidations()) {
                sb.append("  ✗ ").append(validation.getDisplayText(true)).append("\n");
            }

            if (!fieldInfo.getInheritedValidations().isEmpty()) {
                sb.append("\nStill inherited:\n");
                for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getInheritedValidations()) {
                    sb.append("  ✓ ").append(validation.getDisplayText(true)).append("\n");
                }
            }

            return sb.toString();
        } else if (fieldInfo.hasInheritedValidations()) {
            StringBuilder sb = new StringBuilder("✅ Inherited validations\n");
            if (fieldInfo.getTargetEntity() != null && fieldInfo.getEntityField() != null) {
                sb.append("From: ").append(fieldInfo.getTargetEntity().getName())
                        .append(".").append(fieldInfo.getEntityField().getName()).append("\n\n");
            }

            for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getInheritedValidations()) {
                sb.append("  • ").append(validation.getDisplayText(true)).append("\n");
            }

            if (!fieldInfo.getDtoValidations().isEmpty()) {
                sb.append("\nDTO validations:\n");
                for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getDtoValidations()) {
                    sb.append("  + ").append(validation.getDisplayText(true)).append("\n");
                }
            }

            return sb.toString();
        } else if (fieldInfo.hasWarning()) {
            return "⚠️ " + fieldInfo.getWarning();
        } else {
            return "";
        }
    }

    private void navigateToEntity(@NotNull ValidationAnalyzer.FieldValidationInfo fieldInfo) {
        if (fieldInfo.getEntityField() != null) {
            fieldInfo.getEntityField().navigate(true);
        }
    }
}