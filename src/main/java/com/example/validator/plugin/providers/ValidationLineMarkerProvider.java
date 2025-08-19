package com.example.validator.plugin.providers;

import com.example.validator.plugin.icons.ValidationIcons;
import com.example.validator.plugin.utils.PsiUtils;
import com.example.validator.plugin.utils.ValidationAnalyzer;
import com.intellij.codeInsight.daemon.RelatedItemLineMarkerInfo;
import com.intellij.codeInsight.daemon.RelatedItemLineMarkerProvider;
import com.intellij.codeInsight.navigation.NavigationGutterIconBuilder;
import com.intellij.openapi.editor.markup.GutterIconRenderer;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiField;
import com.intellij.psi.PsiIdentifier;
import org.jetbrains.annotations.NotNull;

import javax.swing.*;
import java.util.Collection;

/**
 * Provides gutter icons for fields with inherited validations.
 * Shows different icons based on validation status:
 * - Green check: Has inherited validations
 * - Orange warning: Has overridden validations
 * - Red error: Configuration error
 */
public class ValidationLineMarkerProvider extends RelatedItemLineMarkerProvider {

    private static final String INHERIT_VALIDATION = "com.example.validator.framework.annotation.InheritValidation";

    @Override
    public String getId() {
        return "validation.inheritance.lineMarker";
    }

    @Override
    public boolean isEnabledByDefault() {
        return true;
    }

    @Override
    protected void collectNavigationMarkers(@NotNull PsiElement element,
                                            @NotNull Collection<? super RelatedItemLineMarkerInfo<?>> result) {
        // Only process PsiIdentifier elements (field names)
        if (!(element instanceof PsiIdentifier)) {
            return;
        }

        PsiElement parent = element.getParent();

        // Check if this is a field identifier
        if (!(parent instanceof PsiField)) {
            return;
        }

        PsiField field = (PsiField) parent;

        // Check if field is in a class with @InheritValidation
        PsiClass containingClass = field.getContainingClass();
        if (containingClass == null || !PsiUtils.hasAnnotation(containingClass, INHERIT_VALIDATION)) {
            return;
        }

        // Skip non-validatable fields
        if (!PsiUtils.isValidatableField(field)) {
            return;
        }

        // Analyze the field for validation inheritance (using static cached version for performance)
        ValidationAnalyzer.DtoValidationInfo dtoInfo = ValidationAnalyzer.analyzeDtoClassCached(containingClass);

        if (dtoInfo == null) {
            return;
        }

        // Find validation info for this specific field
        ValidationAnalyzer.FieldValidationInfo fieldInfo = dtoInfo.getFieldInfos().stream()
                .filter(info -> info.getDtoField().equals(field))
                .findFirst()
                .orElse(null);

        if (fieldInfo == null) {
            return;
        }

        // Create line marker based on validation status
        RelatedItemLineMarkerInfo<?> marker = createLineMarker(element, fieldInfo, dtoInfo);
        if (marker != null) {
            result.add(marker);
        }
    }

    private RelatedItemLineMarkerInfo<?> createLineMarker(@NotNull PsiElement element,
                                                          @NotNull ValidationAnalyzer.FieldValidationInfo fieldInfo,
                                                          @NotNull ValidationAnalyzer.DtoValidationInfo dtoInfo) {
        // Determine icon and tooltip based on validation status
        Icon icon;
        String tooltipText;
        GutterIconRenderer.Alignment alignment = GutterIconRenderer.Alignment.LEFT;

        if (fieldInfo.hasError()) {
            // Configuration error (only for @FieldEntity)
            icon = ValidationIcons.ERROR_ICON;
            tooltipText = createErrorTooltip(fieldInfo);
        } else if (fieldInfo.isDtoOnlyField()) {
            // DTO-only field - show info icon or no icon at all
            if (!fieldInfo.getDtoValidations().isEmpty()) {
                // Has DTO validations, show info icon
                icon = ValidationIcons.INFO_ICON;
                tooltipText = createDtoOnlyTooltip(fieldInfo);
            } else {
                // No validations at all, don't show any icon
                return null;
            }
        } else if (fieldInfo.hasOverriddenValidations()) {
            // Has overridden validations
            icon = ValidationIcons.OVERRIDE_ICON;
            tooltipText = createOverrideTooltip(fieldInfo);
        } else if (fieldInfo.hasInheritedValidations()) {
            // Has inherited validations
            icon = ValidationIcons.INHERIT_ICON;
            tooltipText = createInheritanceTooltip(fieldInfo);
        } else if (fieldInfo.hasWarning()) {
            // Has warning (e.g., type mismatch)
            icon = ValidationIcons.WARNING_ICON;
            tooltipText = createWarningTooltip(fieldInfo);
        } else {
            // No validations inherited or defined
            return null;
        }

        // Create navigation targets with immediate tooltip
        NavigationGutterIconBuilder<PsiElement> builder = NavigationGutterIconBuilder.create(icon)
                .setTooltipText(tooltipText)
                .setAlignment(alignment)
                .setPopupTitle("Validation Information")
                .setEmptyPopupText("No navigation target available");

        // Add navigation target to entity field if available, otherwise use the DTO field itself
        if (fieldInfo.getEntityField() != null) {
            builder.setTarget(fieldInfo.getEntityField());
        } else {
            // Must set a target, use the DTO field itself as fallback
            builder.setTarget(fieldInfo.getDtoField());
        }

        return builder.createLineMarkerInfo(element);
    }

    private String createInheritanceTooltip(@NotNull ValidationAnalyzer.FieldValidationInfo fieldInfo) {
        StringBuilder sb = new StringBuilder("<html><body style='font-family: sans-serif; font-size: 12px;'>");

        // Header with source information
        sb.append("<table cellpadding='0' cellspacing='0' border='0' width='100%'>");
        sb.append("<tr><td><b style='color: #0A7E07;'>✓ Validation Inheritance</b></td></tr>");

        if (fieldInfo.getTargetEntity() != null && fieldInfo.getEntityField() != null) {
            sb.append("<tr><td style='color: #787878; padding-top: 4px;'><i>Source: ")
                    .append(fieldInfo.getTargetEntity().getName())
                    .append(".").append(fieldInfo.getEntityField().getName())
                    .append("</i></td></tr>");
        }
        sb.append("</table>");

        // Inherited validations table
        if (!fieldInfo.getInheritedValidations().isEmpty()) {
            sb.append("<table cellpadding='2' cellspacing='0' border='0' style='margin-top: 8px;'>");
            sb.append("<tr><td colspan='2' style='border-bottom: 1px solid #d0d0d0; padding-bottom: 2px;'>");
            sb.append("<b>Inherited from Entity:</b></td></tr>");

            for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getInheritedValidations()) {
                sb.append("<tr><td style='padding: 2px 8px 2px 2px; color: #0A7E07;'>✓</td>");
                sb.append("<td style='font-family: monospace;'>")
                        .append(escapeHtml(validation.getDisplayText(true)))
                        .append("</td></tr>");
            }
            sb.append("</table>");
        }

        // DTO-only validations table
        if (!fieldInfo.getDtoValidations().isEmpty()) {
            sb.append("<table cellpadding='2' cellspacing='0' border='0' style='margin-top: 8px;'>");
            sb.append("<tr><td colspan='2' style='border-bottom: 1px solid #d0d0d0; padding-bottom: 2px;'>");
            sb.append("<b>DTO Validations:</b></td></tr>");

            for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getDtoValidations()) {
                sb.append("<tr><td style='padding: 2px 8px 2px 2px; color: #005ACC;'>+</td>");
                sb.append("<td style='font-family: monospace;'>")
                        .append(escapeHtml(validation.getDisplayText(true)))
                        .append("</td></tr>");
            }
            sb.append("</table>");
        }

        sb.append("<div style='margin-top: 8px; padding-top: 4px; border-top: 1px solid #e0e0e0; color: #787878; font-size: 11px;'>");
        sb.append("<i>Click to navigate to entity field</i>");
        sb.append("</div>");

        sb.append("</body></html>");

        return sb.toString();
    }

    private String createOverrideTooltip(@NotNull ValidationAnalyzer.FieldValidationInfo fieldInfo) {
        StringBuilder sb = new StringBuilder("<html><body style='font-family: sans-serif; font-size: 12px;'>");

        // Header with source information
        sb.append("<table cellpadding='0' cellspacing='0' border='0' width='100%'>");
        sb.append("<tr><td><b style='color: #FFA500;'>⚠ Validation Override</b></td></tr>");

        if (fieldInfo.getTargetEntity() != null && fieldInfo.getEntityField() != null) {
            sb.append("<tr><td style='color: #787878; padding-top: 4px;'><i>Source: ")
                    .append(fieldInfo.getTargetEntity().getName())
                    .append(".").append(fieldInfo.getEntityField().getName())
                    .append("</i></td></tr>");
        }
        sb.append("</table>");

        // Overridden validations table
        if (!fieldInfo.getOverriddenValidations().isEmpty()) {
            sb.append("<table cellpadding='2' cellspacing='0' border='0' style='margin-top: 8px;'>");
            sb.append("<tr><td colspan='2' style='border-bottom: 1px solid #d0d0d0; padding-bottom: 2px;'>");
            sb.append("<b>Overridden from Entity:</b></td></tr>");

            for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getOverriddenValidations()) {
                sb.append("<tr><td style='padding: 2px 8px 2px 2px; color: #FFA500;'>⊗</td>");
                sb.append("<td style='font-family: monospace; text-decoration: line-through; color: #999;'>")
                        .append(escapeHtml(validation.getDisplayText(true)))
                        .append("</td></tr>");
            }
            sb.append("</table>");
        }

        // Still inherited validations table
        if (!fieldInfo.getInheritedValidations().isEmpty()) {
            sb.append("<table cellpadding='2' cellspacing='0' border='0' style='margin-top: 8px;'>");
            sb.append("<tr><td colspan='2' style='border-bottom: 1px solid #d0d0d0; padding-bottom: 2px;'>");
            sb.append("<b>Still Inherited:</b></td></tr>");

            for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getInheritedValidations()) {
                sb.append("<tr><td style='padding: 2px 8px 2px 2px; color: #0A7E07;'>✓</td>");
                sb.append("<td style='font-family: monospace;'>")
                        .append(escapeHtml(validation.getDisplayText(true)))
                        .append("</td></tr>");
            }
            sb.append("</table>");
        }

        // DTO validations table
        if (!fieldInfo.getDtoValidations().isEmpty()) {
            sb.append("<table cellpadding='2' cellspacing='0' border='0' style='margin-top: 8px;'>");
            sb.append("<tr><td colspan='2' style='border-bottom: 1px solid #d0d0d0; padding-bottom: 2px;'>");
            sb.append("<b>DTO Validations:</b></td></tr>");

            for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getDtoValidations()) {
                sb.append("<tr><td style='padding: 2px 8px 2px 2px; color: #005ACC;'>+</td>");
                sb.append("<td style='font-family: monospace;'>")
                        .append(escapeHtml(validation.getDisplayText(true)))
                        .append("</td></tr>");
            }
            sb.append("</table>");
        }

        sb.append("<div style='margin-top: 8px; padding-top: 4px; border-top: 1px solid #e0e0e0; color: #787878; font-size: 11px;'>");
        sb.append("<i>Click to navigate to entity field</i>");
        sb.append("</div>");

        sb.append("</body></html>");

        return sb.toString();
    }

    private String createErrorTooltip(@NotNull ValidationAnalyzer.FieldValidationInfo fieldInfo) {
        StringBuilder sb = new StringBuilder("<html><body>");
        sb.append("<b style='color:red'>Configuration Error</b><br><br>");
        sb.append(escapeHtml(fieldInfo.getError()));

        if (fieldInfo.isExplicitMapping()) {
            sb.append("<br><br><i>Check your @FieldEntity annotation</i>");
        }

        sb.append("</body></html>");
        return sb.toString();
    }

    private String createWarningTooltip(@NotNull ValidationAnalyzer.FieldValidationInfo fieldInfo) {
        StringBuilder sb = new StringBuilder("<html><body>");
        sb.append("<b style='color:orange'>Warning</b><br><br>");
        sb.append(escapeHtml(fieldInfo.getWarning()));
        sb.append("</body></html>");
        return sb.toString();
    }

    private String createDtoOnlyTooltip(@NotNull ValidationAnalyzer.FieldValidationInfo fieldInfo) {
        StringBuilder sb = new StringBuilder("<html><body style='font-family: sans-serif; font-size: 12px;'>");

        // Header
        sb.append("<table cellpadding='0' cellspacing='0' border='0' width='100%'>");
        sb.append("<tr><td><b style='color: #6C6C6C;'>ℹ DTO-Only Field</b></td></tr>");
        sb.append("<tr><td style='color: #787878; padding-top: 4px;'><i>Not mapped to entity</i></td></tr>");
        sb.append("</table>");

        // DTO validations if any
        if (!fieldInfo.getDtoValidations().isEmpty()) {
            sb.append("<table cellpadding='2' cellspacing='0' border='0' style='margin-top: 8px;'>");
            sb.append("<tr><td colspan='2' style='border-bottom: 1px solid #d0d0d0; padding-bottom: 2px;'>");
            sb.append("<b>DTO Validations:</b></td></tr>");

            for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getDtoValidations()) {
                sb.append("<tr><td style='padding: 2px 8px 2px 2px; color: #005ACC;'>•</td>");
                sb.append("<td style='font-family: monospace;'>")
                        .append(escapeHtml(validation.getDisplayText(true)))
                        .append("</td></tr>");
            }
            sb.append("</table>");
        }

        sb.append("<div style='margin-top: 8px; padding-top: 4px; border-top: 1px solid #e0e0e0; color: #787878; font-size: 11px;'>");
        sb.append("<i>This field exists only in the DTO</i>");
        sb.append("</div>");

        sb.append("</body></html>");

        return sb.toString();
    }

    private String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    @Override
    public String getName() {
        return "Validation Inheritance";
    }

    @Override
    public Icon getIcon() {
        return ValidationIcons.MAIN_ICON;
    }
}