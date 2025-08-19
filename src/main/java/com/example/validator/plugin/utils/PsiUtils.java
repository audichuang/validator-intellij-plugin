package com.example.validator.plugin.utils;

import com.intellij.openapi.project.Project;
import com.intellij.psi.*;
import com.intellij.psi.search.GlobalSearchScope;
import com.intellij.psi.util.PsiTreeUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Utility class for PSI (Program Structure Interface) operations.
 */
public final class PsiUtils {

    private PsiUtils() {
        // Utility class
    }

    /**
     * Checks if a class has a specific annotation.
     */
    public static boolean hasAnnotation(@NotNull PsiClass psiClass, @NotNull String annotationFqn) {
        return psiClass.getAnnotation(annotationFqn) != null;
    }

    /**
     * Checks if a field has a specific annotation.
     */
    public static boolean hasAnnotation(@NotNull PsiField field, @NotNull String annotationFqn) {
        return field.getAnnotation(annotationFqn) != null;
    }

    /**
     * Gets the value of an annotation attribute as a string.
     */
    @Nullable
    public static String getAnnotationStringValue(@NotNull PsiAnnotation annotation, @NotNull String attributeName) {
        PsiAnnotationMemberValue value = annotation.findAttributeValue(attributeName);
        if (value instanceof PsiLiteralExpression) {
            Object literalValue = ((PsiLiteralExpression) value).getValue();
            return literalValue instanceof String ? (String) literalValue : null;
        }
        return null;
    }

    /**
     * Gets the value of an annotation attribute as a class.
     */
    @Nullable
    public static PsiClass getAnnotationClassValue(@NotNull PsiAnnotation annotation, @NotNull String attributeName) {
        PsiAnnotationMemberValue value = annotation.findAttributeValue(attributeName);
        if (value instanceof PsiClassObjectAccessExpression) {
            PsiTypeElement typeElement = ((PsiClassObjectAccessExpression) value).getOperand();
            PsiType type = typeElement.getType();
            return getPsiClass(type);
        }
        return null;
    }

    /**
     * Converts a PsiType to PsiClass.
     */
    @Nullable
    public static PsiClass getPsiClass(@NotNull PsiType type) {
        if (type instanceof PsiClassType) {
            return ((PsiClassType) type).resolve();
        }
        return null;
    }

    /**
     * Finds a class by its fully qualified name.
     */
    @Nullable
    public static PsiClass findClass(@NotNull Project project, @NotNull String qualifiedName) {
        JavaPsiFacade facade = JavaPsiFacade.getInstance(project);
        return facade.findClass(qualifiedName, GlobalSearchScope.allScope(project));
    }

    /**
     * Gets all fields from a class including inherited ones.
     */
    @NotNull
    public static List<PsiField> getAllFields(@NotNull PsiClass psiClass) {
        List<PsiField> fields = new ArrayList<>();

        // Add fields from current class
        fields.addAll(Arrays.asList(psiClass.getFields()));

        // Add fields from superclass
        PsiClass superClass = psiClass.getSuperClass();
        if (superClass != null && !"java.lang.Object".equals(superClass.getQualifiedName())) {
            fields.addAll(getAllFields(superClass));
        }

        return fields;
    }

    /**
     * Finds a field by name in a class hierarchy.
     */
    @Nullable
    public static PsiField findField(@NotNull PsiClass psiClass, @NotNull String fieldName) {
        // Check current class
        PsiField field = psiClass.findFieldByName(fieldName, false);
        if (field != null) {
            return field;
        }

        // Check superclass
        PsiClass superClass = psiClass.getSuperClass();
        if (superClass != null && !"java.lang.Object".equals(superClass.getQualifiedName())) {
            return findField(superClass, fieldName);
        }

        return null;
    }

    /**
     * Gets the containing class of an element.
     */
    @Nullable
    public static PsiClass getContainingClass(@NotNull PsiElement element) {
        return PsiTreeUtil.getParentOfType(element, PsiClass.class);
    }

    /**
     * Checks if an element is inside a class with a specific annotation.
     */
    public static boolean isInAnnotatedClass(@NotNull PsiElement element, @NotNull String annotationFqn) {
        PsiClass containingClass = getContainingClass(element);
        return containingClass != null && hasAnnotation(containingClass, annotationFqn);
    }

    /**
     * Gets the simple name from a fully qualified name.
     */
    @NotNull
    public static String getSimpleName(@NotNull String qualifiedName) {
        int lastDot = qualifiedName.lastIndexOf('.');
        return lastDot >= 0 ? qualifiedName.substring(lastDot + 1) : qualifiedName;
    }

    /**
     * Checks if a field should be processed for validation.
     */
    public static boolean isValidatableField(@NotNull PsiField field) {
        PsiModifierList modifierList = field.getModifierList();
        if (modifierList == null) return true;

        // Skip static, transient, and synthetic fields
        return !modifierList.hasModifierProperty(PsiModifier.STATIC) &&
                !modifierList.hasModifierProperty(PsiModifier.TRANSIENT) &&
                !field.getName().startsWith("$");
    }

    /**
     * Gets the PsiIdentifier element from a field (used for line markers).
     */
    @Nullable
    public static PsiIdentifier getFieldIdentifier(@NotNull PsiField field) {
        return field.getNameIdentifier();
    }

    /**
     * Checks if two types are compatible (including primitive/wrapper).
     */
    public static boolean areTypesCompatible(@NotNull PsiType type1, @NotNull PsiType type2) {
        // Direct equality
        if (type1.equals(type2)) {
            return true;
        }

        // Primitive/wrapper compatibility
        if (type1 instanceof PsiPrimitiveType && type2 instanceof PsiClassType) {
            String boxedName = ((PsiPrimitiveType) type1).getBoxedTypeName();
            return Objects.equals(boxedName, type2.getCanonicalText());
        }

        if (type2 instanceof PsiPrimitiveType && type1 instanceof PsiClassType) {
            String boxedName = ((PsiPrimitiveType) type2).getBoxedTypeName();
            return Objects.equals(boxedName, type1.getCanonicalText());
        }

        // Assignability
        return type1.isAssignableFrom(type2) || type2.isAssignableFrom(type1);
    }

    /**
     * Creates a clickable link for navigation in documentation.
     */
    @NotNull
    public static String createNavigationLink(@NotNull PsiClass targetClass, @NotNull String text) {
        String qualifiedName = targetClass.getQualifiedName();
        if (qualifiedName != null) {
            return String.format("<a href=\"psi_element://%s\">%s</a>", qualifiedName, text);
        }
        return text;
    }

    /**
     * Creates a clickable link for a field navigation.
     */
    @NotNull
    public static String createFieldNavigationLink(@NotNull PsiField field) {
        PsiClass containingClass = field.getContainingClass();
        if (containingClass != null && containingClass.getQualifiedName() != null) {
            String link = String.format("psi_element://%s#%s",
                    containingClass.getQualifiedName(), field.getName());
            return String.format("<a href=\"%s\">%s.%s</a>",
                    link, containingClass.getName(), field.getName());
        }
        return field.getName();
    }

    /**
     * Formats annotation for display.
     */
    @NotNull
    public static String formatAnnotation(@NotNull PsiAnnotation annotation) {
        String qualifiedName = annotation.getQualifiedName();
        if (qualifiedName == null) return "@Unknown";

        String simpleName = getSimpleName(qualifiedName);
        PsiAnnotationParameterList paramList = annotation.getParameterList();

        if (paramList.getAttributes().length == 0) {
            return "@" + simpleName;
        }

        StringBuilder sb = new StringBuilder("@").append(simpleName).append("(");
        boolean first = true;

        for (PsiNameValuePair pair : paramList.getAttributes()) {
            if (!first) sb.append(", ");
            first = false;

            String name = pair.getAttributeName();
            PsiAnnotationMemberValue value = pair.getValue();

            if (name == null || "value".equals(name)) {
                sb.append(value != null ? value.getText() : "null");
            } else {
                sb.append(name).append("=").append(value != null ? value.getText() : "null");
            }
        }

        sb.append(")");
        return sb.toString();
    }
}