package com.example.validator.plugin.intentions;

import com.intellij.codeInsight.intention.PsiElementBaseIntentionAction;
import com.intellij.codeInspection.LocalQuickFix;
import com.intellij.codeInspection.ProblemDescriptor;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.psi.*;
import com.intellij.util.IncorrectOperationException;
import org.jetbrains.annotations.NotNull;

/**
 * Quick fix to create a missing field in the entity class.
 */
public class CreateFieldInEntityQuickFix extends PsiElementBaseIntentionAction implements LocalQuickFix {

    private final PsiClass entityClass;
    private final String fieldName;
    private final PsiType fieldType;

    public CreateFieldInEntityQuickFix(@NotNull PsiClass entityClass,
                                       @NotNull String fieldName,
                                       @NotNull PsiType fieldType) {
        this.entityClass = entityClass;
        this.fieldName = fieldName;
        this.fieldType = fieldType;
    }

    @Override
    @NotNull
    public String getText() {
        return String.format("Create field '%s' in entity '%s'", fieldName, entityClass.getName());
    }

    @Override
    @NotNull
    public String getFamilyName() {
        return "Create field in entity";
    }

    @Override
    public void invoke(@NotNull Project project, Editor editor, @NotNull PsiElement element)
            throws IncorrectOperationException {
        WriteCommandAction.runWriteCommandAction(project, () -> {
            createFieldInEntity(project);
        });
    }

    private void createFieldInEntity(@NotNull Project project) {
        PsiElementFactory factory = JavaPsiFacade.getInstance(project).getElementFactory();

        // Create the field with proper type
        String fieldText = String.format("private %s %s;",
                fieldType.getPresentableText(), fieldName);
        PsiField newField = factory.createFieldFromText(fieldText, entityClass);

        // Find insertion point (after last field or at the beginning of class body)
        PsiElement insertionPoint = null;
        PsiField[] fields = entityClass.getFields();

        if (fields.length > 0) {
            // Insert after the last field
            insertionPoint = fields[fields.length - 1];
            entityClass.addAfter(newField, insertionPoint);
        } else {
            // Insert at the beginning of class body
            PsiElement lBrace = entityClass.getLBrace();
            if (lBrace != null) {
                entityClass.addAfter(newField, lBrace);
            }
        }

        // Generate getter and setter only if Lombok is not present
        if (!hasLombokAnnotations(entityClass)) {
            generateGetterSetter(project, newField);
        }
    }

    /**
     * Checks if the class has Lombok annotations that would generate getters/setters.
     */
    private boolean hasLombokAnnotations(@NotNull PsiClass clazz) {
        // Check for common Lombok annotations
        return hasAnnotation(clazz, "lombok.Data") ||
                hasAnnotation(clazz, "lombok.Getter") ||
                hasAnnotation(clazz, "lombok.Setter") ||
                hasAnnotation(clazz, "lombok.Value") ||
                hasAnnotation(clazz, "lombok.Builder");
    }

    /**
     * Checks if a class has a specific annotation.
     */
    private boolean hasAnnotation(@NotNull PsiClass clazz, @NotNull String annotationName) {
        PsiAnnotation annotation = clazz.getAnnotation(annotationName);
        return annotation != null;
    }

    /**
     * Checks if a field has Lombok annotations that would generate getters/setters.
     */
    private boolean hasFieldLombokAnnotations(@NotNull PsiField field) {
        PsiModifierList modifierList = field.getModifierList();
        if (modifierList == null) return false;

        // Check for field-level Lombok annotations
        for (PsiAnnotation annotation : modifierList.getAnnotations()) {
            String qualifiedName = annotation.getQualifiedName();
            if (qualifiedName != null &&
                    (qualifiedName.equals("lombok.Getter") || qualifiedName.equals("lombok.Setter"))) {
                return true;
            }
        }
        return false;
    }

    private void generateGetterSetter(@NotNull Project project, @NotNull PsiField field) {
        PsiElementFactory factory = JavaPsiFacade.getInstance(project).getElementFactory();
        PsiClass containingClass = field.getContainingClass();

        if (containingClass == null) return;

        // Check if field has Lombok annotations
        if (hasFieldLombokAnnotations(field)) {
            return;
        }

        String fieldName = field.getName();
        if (fieldName == null) return;

        String capitalizedName = Character.toUpperCase(fieldName.charAt(0)) +
                fieldName.substring(1);
        PsiType fieldType = field.getType();

        // Check if getter already exists or Lombok @Getter is present
        String getterName = (fieldType == PsiType.BOOLEAN ? "is" : "get") + capitalizedName;
        if (containingClass.findMethodsByName(getterName, false).length == 0 &&
                !hasAnnotation(containingClass, "lombok.Getter")) {
            // Create getter
            String getterText = String.format(
                    "public %s %s() { return %s; }",
                    fieldType.getPresentableText(),
                    getterName,
                    fieldName
            );
            PsiMethod getter = factory.createMethodFromText(getterText, containingClass);
            containingClass.add(getter);
        }

        // Check if setter already exists or Lombok @Setter is present
        String setterName = "set" + capitalizedName;
        if (containingClass.findMethodsByName(setterName, false).length == 0 &&
                !hasAnnotation(containingClass, "lombok.Setter")) {
            // Create setter
            String setterText = String.format(
                    "public void %s(%s %s) { this.%s = %s; }",
                    setterName,
                    fieldType.getPresentableText(),
                    fieldName,
                    fieldName,
                    fieldName
            );
            PsiMethod setter = factory.createMethodFromText(setterText, containingClass);
            containingClass.add(setter);
        }
    }

    @Override
    public boolean isAvailable(@NotNull Project project, Editor editor, @NotNull PsiElement element) {
        return entityClass.isValid() && entityClass.isWritable();
    }

    @Override
    public void applyFix(@NotNull Project project, @NotNull ProblemDescriptor descriptor) {
        invoke(project, null, descriptor.getPsiElement());
    }

    @Override
    @NotNull
    public String getName() {
        return getText();
    }

    @Override
    public boolean startInWriteAction() {
        return false;  // We handle write action ourselves
    }
}