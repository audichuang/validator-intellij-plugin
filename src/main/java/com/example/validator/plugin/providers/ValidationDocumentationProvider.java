package com.example.validator.plugin.providers;

import com.example.validator.plugin.utils.PsiUtils;
import com.example.validator.plugin.utils.ValidationAnalyzer;
import com.intellij.lang.documentation.AbstractDocumentationProvider;
import com.intellij.lang.documentation.DocumentationMarkup;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiField;
import com.intellij.psi.PsiIdentifier;
import com.intellij.psi.util.PsiTreeUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Provides rich documentation for fields with validation inheritance.
 * Shows interactive links to entity fields and styled validation information.
 */
public class ValidationDocumentationProvider extends AbstractDocumentationProvider {

    private static final String INHERIT_VALIDATION = "com.example.validator.framework.annotation.InheritValidation";

    @Override
    public @Nullable String generateDoc(PsiElement element, @Nullable PsiElement originalElement) {
        // Handle field documentation
        PsiField field = findFieldElement(element, originalElement);
        if (field == null) {
            return null;
        }

        // Check if field is in a class with @InheritValidation
        PsiClass containingClass = field.getContainingClass();
        if (containingClass == null || !PsiUtils.hasAnnotation(containingClass, INHERIT_VALIDATION)) {
            return null;
        }

        // Analyze validation inheritance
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

        return generateFieldDocumentation(fieldInfo);
    }

    @Override
    public @Nullable String getQuickNavigateInfo(PsiElement element, PsiElement originalElement) {
        // Provide quick info on Ctrl+hover
        PsiField field = findFieldElement(element, originalElement);
        if (field == null) {
            return null;
        }

        PsiClass containingClass = field.getContainingClass();
        if (containingClass == null || !PsiUtils.hasAnnotation(containingClass, INHERIT_VALIDATION)) {
            return null;
        }

        ValidationAnalyzer.DtoValidationInfo dtoInfo = ValidationAnalyzer.analyzeDtoClassCached(containingClass);
        if (dtoInfo == null) {
            return null;
        }

        ValidationAnalyzer.FieldValidationInfo fieldInfo = dtoInfo.getFieldInfos().stream()
                .filter(info -> info.getDtoField().equals(field))
                .findFirst()
                .orElse(null);

        if (fieldInfo == null) {
            return null;
        }

        // Return brief info for quick navigation
        if (fieldInfo.hasInheritedValidations()) {
            return "Inherited: " + fieldInfo.getInheritedValidations().size() + " validation(s)";
        } else if (fieldInfo.isDtoOnlyField()) {
            return "DTO-only field";
        }

        return null;
    }

    private @Nullable PsiField findFieldElement(PsiElement element, PsiElement originalElement) {
        // Try to find field from various contexts
        if (element instanceof PsiField) {
            return (PsiField) element;
        }

        if (originalElement instanceof PsiField) {
            return (PsiField) originalElement;
        }

        // Try to find field from identifier
        if (originalElement instanceof PsiIdentifier) {
            PsiElement parent = originalElement.getParent();
            if (parent instanceof PsiField) {
                return (PsiField) parent;
            }
        }

        // Try using tree util
        return PsiTreeUtil.getParentOfType(originalElement, PsiField.class);
    }

    private @NotNull String generateFieldDocumentation(@NotNull ValidationAnalyzer.FieldValidationInfo fieldInfo) {
        StringBuilder sb = new StringBuilder();

        // Use IntelliJ's standard documentation markup
        sb.append(DocumentationMarkup.DEFINITION_START);
        sb.append("<b>").append(escapeHtml(fieldInfo.getDtoField().getName())).append("</b>");
        sb.append(DocumentationMarkup.DEFINITION_END);

        // Add content section
        sb.append(DocumentationMarkup.CONTENT_START);

        if (fieldInfo.hasError()) {
            // Error section
            sb.append("<div style='color:red;margin-bottom:8px;'>");
            sb.append("<b>⚠ Configuration Error</b><br/>");
            sb.append(escapeHtml(fieldInfo.getError()));
            sb.append("</div>");
        } else if (fieldInfo.isDtoOnlyField()) {
            // DTO-only field
            sb.append("<div style='margin-bottom:8px;'>");
            sb.append("<b>ℹ DTO-Only Field</b><br/>");
            sb.append("<i style='color:#787878;'>This field is not mapped to any entity</i>");
            sb.append("</div>");
        } else {
            // Source information with PSI link
            if (fieldInfo.getTargetEntity() != null && fieldInfo.getEntityField() != null) {
                sb.append("<div style='margin-bottom:8px;'>");
                sb.append("<b>Source:</b> ");
                sb.append(createPsiElementLink(fieldInfo.getEntityField(),
                        fieldInfo.getTargetEntity().getName() + "." + fieldInfo.getEntityField().getName()));
                sb.append("</div>");
            }
        }

        // Inherited validations section
        if (!fieldInfo.getInheritedValidations().isEmpty()) {
            sb.append(DocumentationMarkup.SECTIONS_START);
            sb.append(DocumentationMarkup.SECTION_HEADER_START);
            sb.append("<span style='color:#0A7E07;'>✓ Inherited Validations</span>");
            sb.append(DocumentationMarkup.SECTION_SEPARATOR);
            sb.append("</td></tr>");  // Close the section header

            sb.append("<table cellpadding='2' cellspacing='0' border='0'>");
            for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getInheritedValidations()) {
                sb.append("<tr>");
                sb.append("<td style='padding-right:10px;'><code style='color:#0A7E07;'>");
                sb.append(escapeHtml(validation.getDisplayText(true)));
                sb.append("</code></td>");
                sb.append("</tr>");
            }
            sb.append("</table>");
            sb.append(DocumentationMarkup.SECTIONS_END);
        }

        // Overridden validations section
        if (!fieldInfo.getOverriddenValidations().isEmpty()) {
            sb.append(DocumentationMarkup.SECTIONS_START);
            sb.append(DocumentationMarkup.SECTION_HEADER_START);
            sb.append("<span style='color:#FFA500;'>⊗ Overridden Validations</span>");
            sb.append(DocumentationMarkup.SECTION_SEPARATOR);
            sb.append("</td></tr>");  // Close the section header

            sb.append("<table cellpadding='2' cellspacing='0' border='0'>");
            for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getOverriddenValidations()) {
                sb.append("<tr>");
                sb.append("<td style='padding-right:10px;'><code style='text-decoration:line-through;color:#999;'>");
                sb.append(escapeHtml(validation.getDisplayText(true)));
                sb.append("</code></td>");
                sb.append("</tr>");
            }
            sb.append("</table>");
            sb.append(DocumentationMarkup.SECTIONS_END);
        }

        // DTO validations section
        if (!fieldInfo.getDtoValidations().isEmpty()) {
            sb.append(DocumentationMarkup.SECTIONS_START);
            sb.append(DocumentationMarkup.SECTION_HEADER_START);
            sb.append("<span style='color:#005ACC;'>+ DTO Validations</span>");
            sb.append(DocumentationMarkup.SECTION_SEPARATOR);
            sb.append("</td></tr>");  // Close the section header

            sb.append("<table cellpadding='2' cellspacing='0' border='0'>");
            for (ValidationAnalyzer.ValidationAnnotationInfo validation : fieldInfo.getDtoValidations()) {
                sb.append("<tr>");
                sb.append("<td style='padding-right:10px;'><code style='color:#005ACC;'>");
                sb.append(escapeHtml(validation.getDisplayText(true)));
                sb.append("</code></td>");
                sb.append("</tr>");
            }
            sb.append("</table>");
            sb.append(DocumentationMarkup.SECTIONS_END);
        }

        sb.append(DocumentationMarkup.CONTENT_END);

        return sb.toString();
    }

    /**
     * Creates a PSI element link for navigation within documentation.
     * Users can click these links to navigate directly to the referenced element.
     */
    private String createPsiElementLink(@NotNull PsiElement element, @NotNull String linkText) {
        if (element instanceof PsiField) {
            PsiField field = (PsiField) element;
            PsiClass containingClass = field.getContainingClass();
            if (containingClass != null) {
                String qualifiedName = containingClass.getQualifiedName();
                if (qualifiedName != null) {
                    // Create a navigable link using psi_element protocol
                    return String.format("<a href=\"psi_element://%s#%s\">%s</a>",
                            qualifiedName, field.getName(), linkText);
                }
            }
        } else if (element instanceof PsiClass) {
            String qualifiedName = ((PsiClass) element).getQualifiedName();
            if (qualifiedName != null) {
                return String.format("<a href=\"psi_element://%s\">%s</a>",
                        qualifiedName, linkText);
            }
        }

        // Fallback to plain text if link cannot be created
        return linkText;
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