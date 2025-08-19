package com.example.validator.plugin.navigation;

import com.example.validator.plugin.utils.PsiUtils;
import com.example.validator.plugin.utils.ValidationAnalyzer;
import com.intellij.find.findUsages.FindUsagesHandler;
import com.intellij.find.findUsages.FindUsagesHandlerFactory;
import com.intellij.find.findUsages.FindUsagesOptions;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.progress.ProgressIndicator;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiField;
import com.intellij.psi.PsiReference;
import com.intellij.psi.search.GlobalSearchScope;
import com.intellij.psi.search.SearchScope;
import com.intellij.psi.search.searches.AllClassesSearch;
import com.intellij.usageView.UsageInfo;
import com.intellij.util.Processor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Factory for creating custom FindUsagesHandler for entity fields.
 * Enables finding all DTO fields that inherit from an entity field.
 */
public class ValidationFindUsagesHandlerFactory extends FindUsagesHandlerFactory {

    private static final String INHERIT_VALIDATION = "com.example.validator.framework.annotation.InheritValidation";

    @Override
    public boolean canFindUsages(@NotNull PsiElement element) {
        // Can find usages for entity fields
        if (element instanceof PsiField) {
            PsiField field = (PsiField) element;
            PsiClass containingClass = field.getContainingClass();

            // Check if this is an entity field
            if (containingClass != null) {
                return isEntityClass(containingClass);
            }
        }
        return false;
    }

    @Override
    public @Nullable FindUsagesHandler createFindUsagesHandler(@NotNull PsiElement element, boolean forHighlightUsages) {
        if (!canFindUsages(element)) {
            return null;
        }

        return new ValidationFindUsagesHandler(element);
    }

    private boolean isEntityClass(@NotNull PsiClass clazz) {
        // Check for JPA annotations
        return PsiUtils.hasAnnotation(clazz, "javax.persistence.Entity") ||
                PsiUtils.hasAnnotation(clazz, "jakarta.persistence.Entity");
    }

    /**
     * Custom FindUsagesHandler that finds DTO fields inheriting from entity fields.
     */
    private static class ValidationFindUsagesHandler extends FindUsagesHandler {

        protected ValidationFindUsagesHandler(@NotNull PsiElement psiElement) {
            super(psiElement);
        }

        public @NotNull Collection<PsiReference> findReferencesToHighlight(@NotNull PsiElement target,
                                                                           @NotNull GlobalSearchScope searchScope) {
            List<PsiReference> references = new ArrayList<>();

            if (target instanceof PsiField) {
                PsiField entityField = (PsiField) target;

                // Find all DTOs that inherit from this entity field
                findDtoUsages(entityField, searchScope, reference -> {
                    references.add(reference);
                    return true;
                });
            }

            return references;
        }

        @Override
        public boolean processElementUsages(@NotNull PsiElement element,
                                            @NotNull Processor<? super UsageInfo> processor,
                                            @NotNull FindUsagesOptions options) {
            if (element instanceof PsiField) {
                PsiField entityField = (PsiField) element;
                Project project = entityField.getProject();
                SearchScope searchScope = options.searchScope;
                GlobalSearchScope scope = searchScope instanceof GlobalSearchScope ?
                        (GlobalSearchScope) searchScope : GlobalSearchScope.projectScope(project);

                // Find all DTOs that inherit from this entity field
                return findDtoUsages(entityField, scope, reference -> {
                    UsageInfo usageInfo = new UsageInfo(reference);
                    return processor.process(usageInfo);
                });
            }

            return super.processElementUsages(element, processor, options);
        }

        /**
         * Find all DTO fields that inherit validations from the given entity field.
         */
        private boolean findDtoUsages(@NotNull PsiField entityField,
                                      @NotNull GlobalSearchScope scope,
                                      @NotNull Processor<? super PsiReference> processor) {
            PsiClass entityClass = entityField.getContainingClass();
            if (entityClass == null) {
                return true;
            }

            // Progress indicator for long-running searches
            ProgressIndicator indicator = ProgressManager.getInstance().getProgressIndicator();

            // Search for all classes with @InheritValidation
            return AllClassesSearch.search(scope, entityField.getProject()).forEach(psiClass -> {
                if (indicator != null && indicator.isCanceled()) {
                    return false;
                }

                return ReadAction.compute(() -> {
                    // Check if class has @InheritValidation
                    if (!PsiUtils.hasAnnotation(psiClass, INHERIT_VALIDATION)) {
                        return true; // Continue searching
                    }

                    if (indicator != null) {
                        indicator.setText("Analyzing " + psiClass.getName());
                    }

                    // Analyze this DTO
                    ValidationAnalyzer.DtoValidationInfo dtoInfo = ValidationAnalyzer.analyzeDtoClassCached(psiClass);
                    if (dtoInfo == null) {
                        return true;
                    }

                    // Check each field in the DTO
                    for (ValidationAnalyzer.FieldValidationInfo fieldInfo : dtoInfo.getFieldInfos()) {
                        // Check if this DTO field inherits from our entity field
                        if (entityField.equals(fieldInfo.getEntityField())) {
                            // Create a reference from DTO field to entity field
                            PsiField dtoField = fieldInfo.getDtoField();
                            if (dtoField != null) {
                                // Create a custom reference
                                PsiReference reference = new ValidationFieldReference(dtoField, entityField);
                                if (!processor.process(reference)) {
                                    return false; // Stop searching if processor returns false
                                }
                            }
                        }
                    }

                    return true; // Continue searching
                });
            });
        }
    }

    /**
     * Custom PsiReference to represent the relationship between DTO field and entity field.
     */
    private static class ValidationFieldReference implements PsiReference {
        private final PsiField dtoField;
        private final PsiField entityField;

        public ValidationFieldReference(@NotNull PsiField dtoField, @NotNull PsiField entityField) {
            this.dtoField = dtoField;
            this.entityField = entityField;
        }

        @Override
        public @NotNull PsiElement getElement() {
            return dtoField;
        }

        @Override
        public @NotNull TextRange getRangeInElement() {
            return new TextRange(0, dtoField.getNameIdentifier().getTextLength());
        }

        @Override
        public @Nullable PsiElement resolve() {
            return entityField;
        }

        @Override
        public @NotNull String getCanonicalText() {
            PsiClass entityClass = entityField.getContainingClass();
            if (entityClass != null) {
                return entityClass.getName() + "." + entityField.getName();
            }
            return entityField.getName();
        }

        @Override
        public PsiElement handleElementRename(@NotNull String newElementName) {
            // Not supported for now
            return dtoField;
        }

        @Override
        public PsiElement bindToElement(@NotNull PsiElement element) {
            // Not supported for now
            return dtoField;
        }

        @Override
        public boolean isReferenceTo(@NotNull PsiElement element) {
            return element.equals(entityField);
        }

        @Override
        public boolean isSoft() {
            return true;
        }
    }
}