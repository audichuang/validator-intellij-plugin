package com.example.validator.plugin.providers;

import com.example.validator.plugin.icons.ValidationIcons;
import com.example.validator.plugin.utils.PsiUtils;
import com.example.validator.plugin.utils.ValidationAnalyzer;
import com.intellij.codeInsight.daemon.LineMarkerInfo;
import com.intellij.codeInsight.daemon.LineMarkerProvider;
import com.intellij.openapi.editor.markup.GutterIconRenderer;
import com.intellij.openapi.ui.popup.Balloon;
import com.intellij.openapi.ui.popup.JBPopupFactory;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiField;
import com.intellij.psi.PsiIdentifier;
import com.intellij.ui.awt.RelativePoint;
import com.intellij.util.ui.UIUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;

/**
 * 點擊立即顯示 tooltip 的 LineMarkerProvider
 */
public class ClickableValidationLineMarkerProvider implements LineMarkerProvider {

    private static final String INHERIT_VALIDATION = "com.example.validator.framework.annotation.InheritValidation";

    @Override
    public @Nullable LineMarkerInfo<?> getLineMarkerInfo(@NotNull PsiElement element) {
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

        // Analyze the field for validation inheritance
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
        return createLineMarker(element, fieldInfo);
    }

    private LineMarkerInfo<?> createLineMarker(@NotNull PsiElement element,
                                               @NotNull ValidationAnalyzer.FieldValidationInfo fieldInfo) {
        // Determine icon and tooltip based on validation status
        Icon icon;
        String tooltipText;
        String popupContent;

        if (fieldInfo.hasError()) {
            icon = ValidationIcons.ERROR_ICON;
            tooltipText = "Configuration Error - Click for details";
            popupContent = createErrorPopup(fieldInfo);
        } else if (fieldInfo.isDtoOnlyField()) {
            if (!fieldInfo.getDtoValidations().isEmpty()) {
                icon = ValidationIcons.INFO_ICON;
                tooltipText = "DTO-Only Field - Click for details";
                popupContent = createDtoOnlyPopup(fieldInfo);
            } else {
                return null;
            }
        } else if (fieldInfo.hasOverriddenValidations()) {
            icon = ValidationIcons.OVERRIDE_ICON;
            tooltipText = "Validation Override - Click for details, Ctrl+Click to navigate";
            popupContent = createOverridePopup(fieldInfo);
        } else if (fieldInfo.hasInheritedValidations()) {
            icon = ValidationIcons.INHERIT_ICON;
            tooltipText = "Inherited Validations - Click for details, Ctrl+Click to navigate";
            popupContent = createInheritancePopup(fieldInfo);
        } else if (fieldInfo.hasWarning()) {
            icon = ValidationIcons.WARNING_ICON;
            tooltipText = "Warning - Click for details";
            popupContent = createWarningPopup(fieldInfo);
        } else {
            return null;
        }

        // Create LineMarkerInfo with click handler
        return new LineMarkerInfo<>(
                element,
                element.getTextRange(),
                icon,
                psiElement -> tooltipText,  // Simple tooltip on hover
                (mouseEvent, psiElement) -> {
                    // Check if Ctrl is pressed
                    if (mouseEvent.isControlDown() || mouseEvent.isMetaDown()) {
                        // Ctrl+Click - navigate to entity field (like standard IDE behavior)
                        if (fieldInfo.getEntityField() != null) {
                            fieldInfo.getEntityField().navigate(true);
                        }
                    } else {
                        // Normal click - show immediate popup with validation details
                        showImmediatePopup(mouseEvent, popupContent);
                    }
                },
                GutterIconRenderer.Alignment.LEFT,
                () -> "Validation Information"
        );
    }

    private void showImmediatePopup(@NotNull MouseEvent e, @NotNull String content) {
        // Create HTML component with the content
        JLabel label = new JLabel(content);
        label.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // Create and show balloon popup
        JBPopupFactory.getInstance()
                .createBalloonBuilder(label)
                .setFillColor(UIUtil.getPanelBackground())
                .setHideOnClickOutside(true)
                .setHideOnKeyOutside(true)
                .setHideOnAction(true)
                .setAnimationCycle(0)  // No animation for instant display
                .createBalloon()
                .show(new RelativePoint(e.getComponent(), new Point(e.getX() + 20, e.getY())),
                        Balloon.Position.atRight);
    }

    private String createInheritancePopup(@NotNull ValidationAnalyzer.FieldValidationInfo fieldInfo) {
        StringBuilder sb = new StringBuilder("<html><body style='width:300px;'>");
        sb.append("<h3 style='color:#0A7E07;margin:0;'>✓ Inherited Validations</h3>");

        if (fieldInfo.getTargetEntity() != null && fieldInfo.getEntityField() != null) {
            sb.append("<p style='color:#787878;margin:5px 0;'>Source: <b>")
                    .append(fieldInfo.getTargetEntity().getName())
                    .append(".").append(fieldInfo.getEntityField().getName())
                    .append("</b></p>");
        }

        if (!fieldInfo.getInheritedValidations().isEmpty()) {
            sb.append("<p style='margin:5px 0;'><b>From Entity:</b></p><ul style='margin:5px 0;'>");
            for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getInheritedValidations()) {
                sb.append("<li style='color:#0A7E07;'>")
                        .append(escapeHtml(validation.getDisplayText(true)))
                        .append("</li>");
            }
            sb.append("</ul>");
        }

        if (!fieldInfo.getDtoValidations().isEmpty()) {
            sb.append("<p style='margin:5px 0;'><b>DTO Only:</b></p><ul style='margin:5px 0;'>");
            for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getDtoValidations()) {
                sb.append("<li style='color:#005ACC;'>")
                        .append(escapeHtml(validation.getDisplayText(true)))
                        .append("</li>");
            }
            sb.append("</ul>");
        }

        sb.append("<hr style='margin:10px 0;border:none;border-top:1px solid #e0e0e0;'>");
        sb.append("<p style='color:#787878;font-size:11px;margin:0;'>Ctrl+Click to navigate to entity field | F1 for documentation</p>");
        sb.append("</body></html>");

        return sb.toString();
    }

    private String createOverridePopup(@NotNull ValidationAnalyzer.FieldValidationInfo fieldInfo) {
        StringBuilder sb = new StringBuilder("<html><body style='width:300px;'>");
        sb.append("<h3 style='color:#FFA500;margin:0;'>⚠ Validation Override</h3>");

        if (fieldInfo.getTargetEntity() != null && fieldInfo.getEntityField() != null) {
            sb.append("<p style='color:#787878;margin:5px 0;'>Source: <b>")
                    .append(fieldInfo.getTargetEntity().getName())
                    .append(".").append(fieldInfo.getEntityField().getName())
                    .append("</b></p>");
        }

        if (!fieldInfo.getOverriddenValidations().isEmpty()) {
            sb.append("<p style='margin:5px 0;'><b>Overridden:</b></p><ul style='margin:5px 0;'>");
            for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getOverriddenValidations()) {
                sb.append("<li style='color:#999;text-decoration:line-through;'>")
                        .append(escapeHtml(validation.getDisplayText(true)))
                        .append("</li>");
            }
            sb.append("</ul>");
        }

        if (!fieldInfo.getInheritedValidations().isEmpty()) {
            sb.append("<p style='margin:5px 0;'><b>Still Active:</b></p><ul style='margin:5px 0;'>");
            for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getInheritedValidations()) {
                sb.append("<li style='color:#0A7E07;'>")
                        .append(escapeHtml(validation.getDisplayText(true)))
                        .append("</li>");
            }
            sb.append("</ul>");
        }

        if (!fieldInfo.getDtoValidations().isEmpty()) {
            sb.append("<p style='margin:5px 0;'><b>DTO Only:</b></p><ul style='margin:5px 0;'>");
            for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getDtoValidations()) {
                sb.append("<li style='color:#005ACC;'>")
                        .append(escapeHtml(validation.getDisplayText(true)))
                        .append("</li>");
            }
            sb.append("</ul>");
        }

        sb.append("</body></html>");
        return sb.toString();
    }

    private String createErrorPopup(@NotNull ValidationAnalyzer.FieldValidationInfo fieldInfo) {
        return "<html><body style='width:300px;'>" +
                "<h3 style='color:red;margin:0;'>✗ Configuration Error</h3>" +
                "<p style='margin:10px 0;'>" + escapeHtml(fieldInfo.getError()) + "</p>" +
                (fieldInfo.isExplicitMapping() ?
                        "<p style='color:#787878;font-style:italic;'>Check your @FieldEntity annotation</p>" : "") +
                "</body></html>";
    }

    private String createWarningPopup(@NotNull ValidationAnalyzer.FieldValidationInfo fieldInfo) {
        return "<html><body style='width:300px;'>" +
                "<h3 style='color:orange;margin:0;'>⚠ Warning</h3>" +
                "<p style='margin:10px 0;'>" + escapeHtml(fieldInfo.getWarning()) + "</p>" +
                "</body></html>";
    }

    private String createDtoOnlyPopup(@NotNull ValidationAnalyzer.FieldValidationInfo fieldInfo) {
        StringBuilder sb = new StringBuilder("<html><body style='width:300px;'>");
        sb.append("<h3 style='color:#6C6C6C;margin:0;'>ℹ DTO-Only Field</h3>");
        sb.append("<p style='color:#787878;margin:5px 0;'>This field is not mapped to any entity</p>");

        if (!fieldInfo.getDtoValidations().isEmpty()) {
            sb.append("<p style='margin:5px 0;'><b>DTO Validations:</b></p><ul style='margin:5px 0;'>");
            for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getDtoValidations()) {
                sb.append("<li style='color:#005ACC;'>")
                        .append(escapeHtml(validation.getDisplayText(true)))
                        .append("</li>");
            }
            sb.append("</ul>");
        }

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
}