package com.example.validator.plugin.providers;

import com.example.validator.plugin.icons.ValidationIcons;
import com.example.validator.plugin.utils.PsiUtils;
import com.example.validator.plugin.utils.ValidationAnalyzer;
import com.intellij.codeInsight.daemon.LineMarkerInfo;
import com.intellij.codeInsight.daemon.LineMarkerProvider;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.editor.markup.GutterIconRenderer;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiField;
import com.intellij.psi.PsiIdentifier;
import com.intellij.util.Function;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import java.awt.*;

/**
 * LineMarkerProvider with instant tooltip display using HelpTooltip API.
 * This implementation shows tooltips immediately on mouse hover.
 */
public class InstantTooltipLineMarkerProvider implements LineMarkerProvider {

    private static final String INHERIT_VALIDATION = "com.example.validator.framework.annotation.InheritValidation";
    private static final int TOOLTIP_DELAY = 0; // Immediate display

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

        // Create line marker with instant tooltip
        return createInstantTooltipLineMarker(element, fieldInfo);
    }

    @Nullable
    private LineMarkerInfo<PsiElement> createInstantTooltipLineMarker(@NotNull PsiElement element,
                                                                      @NotNull ValidationAnalyzer.FieldValidationInfo fieldInfo) {
        // Determine icon based on validation status
        Icon icon = getIcon(fieldInfo);
        if (icon == null) {
            return null;
        }

        // Create tooltip content
        String title = getTooltipTitle(fieldInfo);
        String description = getTooltipDescription(fieldInfo);
        String link = fieldInfo.getEntityField() != null ? "Navigate to entity field" : null;

        // Create a custom icon renderer with instant tooltip
        Icon iconWithTooltip = new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                icon.paintIcon(c, g, x, y);
            }

            @Override
            public int getIconWidth() {
                return icon.getIconWidth();
            }

            @Override
            public int getIconHeight() {
                return icon.getIconHeight();
            }
        };

        // Create line marker with custom mouse handling
        return new LineMarkerInfo<PsiElement>(
                element,
                element.getTextRange(),
                iconWithTooltip,
                new Function<PsiElement, String>() {
                    @Override
                    public String fun(PsiElement element) {
                        // Fallback tooltip for older IDEs
                        return title + "\n" + description;
                    }
                },
                (e, elt) -> navigateToEntity(fieldInfo),
                GutterIconRenderer.Alignment.LEFT,
                () -> "Validation Status"
        ) {
            @Override
            public GutterIconRenderer createGutterRenderer() {
                return new GutterIconRenderer() {
                    @Override
                    public @NotNull Icon getIcon() {
                        return iconWithTooltip;
                    }

                    @Override
                    public @Nullable String getTooltipText() {
                        // Return null to use custom tooltip handling
                        return null;
                    }

                    @Override
                    public boolean isNavigateAction() {
                        return fieldInfo.getEntityField() != null;
                    }

                    @Override
                    public @NotNull Alignment getAlignment() {
                        return Alignment.LEFT;
                    }

                    @Override
                    public @Nullable AnAction getClickAction() {
                        if (fieldInfo.getEntityField() != null) {
                            return new AnAction() {
                                @Override
                                public void actionPerformed(@NotNull AnActionEvent e) {
                                    navigateToEntity(fieldInfo);
                                }
                            };
                        }
                        return null;
                    }

                    @Override
                    public boolean equals(Object obj) {
                        return obj == this;
                    }

                    @Override
                    public int hashCode() {
                        return System.identityHashCode(this);
                    }
                };
            }
        };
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
    private String getTooltipTitle(@NotNull ValidationAnalyzer.FieldValidationInfo fieldInfo) {
        if (fieldInfo.hasError()) {
            return "Configuration Error";
        } else if (fieldInfo.isDtoOnlyField()) {
            return "DTO-only Field";
        } else if (fieldInfo.hasOverriddenValidations()) {
            return "Overridden Validations";
        } else if (fieldInfo.hasInheritedValidations()) {
            return "Inherited Validations";
        } else if (fieldInfo.hasWarning()) {
            return "Warning";
        } else {
            return "Validation Status";
        }
    }

    @NotNull
    private String getTooltipDescription(@NotNull ValidationAnalyzer.FieldValidationInfo fieldInfo) {
        StringBuilder sb = new StringBuilder();

        if (fieldInfo.hasError()) {
            sb.append(fieldInfo.getError());
        } else if (fieldInfo.isDtoOnlyField()) {
            sb.append("This field exists only in the DTO\n");
            if (!fieldInfo.getDtoValidations().isEmpty()) {
                sb.append("\nDTO Validations:\n");
                for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getDtoValidations()) {
                    sb.append("• ").append(validation.getDisplayText(true)).append("\n");
                }
            }
        } else {
            if (fieldInfo.getTargetEntity() != null && fieldInfo.getEntityField() != null) {
                sb.append("Source: ").append(fieldInfo.getTargetEntity().getName())
                        .append(".").append(fieldInfo.getEntityField().getName()).append("\n\n");
            }

            if (fieldInfo.hasOverriddenValidations()) {
                sb.append("Overridden:\n");
                for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getOverriddenValidations()) {
                    sb.append("✗ ").append(validation.getDisplayText(true)).append("\n");
                }
                sb.append("\n");
            }

            if (fieldInfo.hasInheritedValidations()) {
                sb.append("Inherited:\n");
                for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getInheritedValidations()) {
                    sb.append("✓ ").append(validation.getDisplayText(true)).append("\n");
                }
                sb.append("\n");
            }

            if (!fieldInfo.getDtoValidations().isEmpty()) {
                sb.append("DTO Validations:\n");
                for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getDtoValidations()) {
                    sb.append("+ ").append(validation.getDisplayText(true)).append("\n");
                }
            }

            if (fieldInfo.hasWarning()) {
                sb.append("\n⚠ ").append(fieldInfo.getWarning());
            }
        }

        return sb.toString();
    }

    private void navigateToEntity(@NotNull ValidationAnalyzer.FieldValidationInfo fieldInfo) {
        if (fieldInfo.getEntityField() != null) {
            fieldInfo.getEntityField().navigate(true);
        }
    }

}