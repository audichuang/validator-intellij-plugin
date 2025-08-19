package com.example.validator.plugin.utils;

import com.intellij.openapi.project.Project;
import com.intellij.psi.*;
import com.intellij.psi.util.CachedValueProvider;
import com.intellij.psi.util.CachedValuesManager;
import com.intellij.psi.util.PsiModificationTracker;
import com.intellij.psi.util.PsiTypesUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Core analyzer for validation inheritance framework.
 * Analyzes DTOs and Entities to extract validation information.
 */
public class ValidationAnalyzer {

    private static final String INHERIT_VALIDATION = "com.example.validator.framework.annotation.InheritValidation";
    private static final String FIELD_ENTITY = "com.example.validator.framework.annotation.FieldEntity";

    // Jakarta validation annotations
    private static final Set<String> VALIDATION_ANNOTATIONS = Set.of(
            "jakarta.validation.constraints.NotNull",
            "jakarta.validation.constraints.NotEmpty",
            "jakarta.validation.constraints.NotBlank",
            "jakarta.validation.constraints.Size",
            "jakarta.validation.constraints.Min",
            "jakarta.validation.constraints.Max",
            "jakarta.validation.constraints.Pattern",
            "jakarta.validation.constraints.Email",
            "jakarta.validation.constraints.DecimalMin",
            "jakarta.validation.constraints.DecimalMax",
            "jakarta.validation.constraints.Positive",
            "jakarta.validation.constraints.Negative",
            "jakarta.validation.constraints.Future",
            "jakarta.validation.constraints.Past",
            "jakarta.validation.constraints.AssertTrue",
            "jakarta.validation.constraints.AssertFalse",
            "jakarta.validation.constraints.Digits",
            "jakarta.validation.Valid"
    );

    // Existence validations (not inherited)
    private static final Set<String> EXISTENCE_VALIDATIONS = Set.of(
            "jakarta.validation.constraints.NotNull",
            "jakarta.validation.constraints.NotEmpty",
            "jakarta.validation.constraints.NotBlank",
            "jakarta.validation.constraints.Null",
            "jakarta.validation.constraints.AssertTrue",
            "jakarta.validation.constraints.AssertFalse"
    );

    private final Project project;

    public ValidationAnalyzer(@NotNull Project project) {
        this.project = project;
    }

    /**
     * Analyzes a DTO class for validation inheritance with caching.
     * This method should be used by UI components (LineMarkerProvider, Annotator) for better performance.
     */
    @Nullable
    public DtoValidationInfo analyzeDtoClassWithCache(@NotNull PsiClass dtoClass) {
        return CachedValuesManager.getCachedValue(dtoClass, new CachedValueProvider<DtoValidationInfo>() {
            @Override
            public @Nullable Result<DtoValidationInfo> compute() {
                // Create a new analyzer instance for the computation
                ValidationAnalyzer analyzer = new ValidationAnalyzer(dtoClass.getProject());
                DtoValidationInfo result = analyzer.analyzeDtoClass(dtoClass);

                // Collect dependencies for cache invalidation
                Set<Object> dependencies = new HashSet<>();
                dependencies.add(dtoClass);

                // Add entity class as dependency
                if (result != null && result.getEntityClass() != null) {
                    dependencies.add(result.getEntityClass());

                    // Add all referenced entity fields as dependencies
                    for (FieldValidationInfo fieldInfo : result.getFieldInfos()) {
                        if (fieldInfo.getEntityField() != null) {
                            dependencies.add(fieldInfo.getEntityField());
                        }
                        if (fieldInfo.getTargetEntity() != null) {
                            dependencies.add(fieldInfo.getTargetEntity());
                        }
                    }
                }

                // Use PsiModificationTracker for general PSI changes
                dependencies.add(PsiModificationTracker.MODIFICATION_COUNT);

                return Result.create(result, dependencies.toArray());
            }
        });
    }

    /**
     * Static method for analyzing DTO class with caching.
     * This avoids the lambda capture issue with instance methods.
     */
    @Nullable
    public static DtoValidationInfo analyzeDtoClassCached(@NotNull PsiClass dtoClass) {
        return CachedValuesManager.getCachedValue(dtoClass, new CachedValueProvider<DtoValidationInfo>() {
            @Override
            public @Nullable Result<DtoValidationInfo> compute() {
                ValidationAnalyzer analyzer = new ValidationAnalyzer(dtoClass.getProject());
                DtoValidationInfo result = analyzer.analyzeDtoClass(dtoClass);

                // Collect dependencies for cache invalidation
                Set<Object> dependencies = new HashSet<>();
                dependencies.add(dtoClass);

                // Add entity class as dependency
                if (result != null && result.getEntityClass() != null) {
                    dependencies.add(result.getEntityClass());

                    // Add all referenced entity fields as dependencies
                    for (FieldValidationInfo fieldInfo : result.getFieldInfos()) {
                        if (fieldInfo.getEntityField() != null) {
                            dependencies.add(fieldInfo.getEntityField());
                        }
                        if (fieldInfo.getTargetEntity() != null) {
                            dependencies.add(fieldInfo.getTargetEntity());
                        }
                    }
                }

                // Use PsiModificationTracker for general PSI changes
                dependencies.add(PsiModificationTracker.MODIFICATION_COUNT);

                return Result.create(result, dependencies.toArray());
            }
        });
    }

    /**
     * Analyzes a DTO class for validation inheritance.
     * This is the core analysis method without caching.
     */
    @Nullable
    public DtoValidationInfo analyzeDtoClass(@NotNull PsiClass dtoClass) {
        PsiAnnotation inheritAnnotation = dtoClass.getAnnotation(INHERIT_VALIDATION);
        if (inheritAnnotation == null) {
            return null;
        }

        PsiClass entityClass = getEntityClassFromAnnotation(inheritAnnotation);
        if (entityClass == null) {
            return null;
        }

        DtoValidationInfo info = new DtoValidationInfo(dtoClass, entityClass);

        // Analyze each field
        for (PsiField dtoField : dtoClass.getFields()) {
            if (shouldSkipField(dtoField)) continue;

            FieldValidationInfo fieldInfo = analyzeField(dtoField, entityClass);
            if (fieldInfo != null) {
                info.addFieldInfo(fieldInfo);
            }
        }

        return info;
    }

    /**
     * Analyzes a single DTO field for validation inheritance.
     */
    @Nullable
    public FieldValidationInfo analyzeField(@NotNull PsiField dtoField, @NotNull PsiClass defaultEntity) {
        String fieldName = dtoField.getName();
        FieldValidationInfo info = new FieldValidationInfo(dtoField);

        // Check for @FieldEntity annotation
        PsiAnnotation fieldEntityAnnotation = dtoField.getAnnotation(FIELD_ENTITY);

        PsiClass targetEntity;
        String targetFieldName;

        if (fieldEntityAnnotation != null) {
            // Explicit mapping - show error if field not found
            targetEntity = getEntityClassFromFieldEntity(fieldEntityAnnotation);
            if (targetEntity == null) {
                targetEntity = defaultEntity;
            }

            targetFieldName = getFieldNameFromFieldEntity(fieldEntityAnnotation);
            if (targetFieldName == null || targetFieldName.isEmpty()) {
                targetFieldName = fieldName;
            }

            info.setExplicitMapping(true);
        } else {
            // Implicit mapping
            targetEntity = defaultEntity;
            targetFieldName = fieldName;
            info.setExplicitMapping(false);
        }

        // Find entity field
        PsiField entityField = targetEntity.findFieldByName(targetFieldName, true);
        if (entityField == null) {
            // Only set error for explicit mappings (@FieldEntity)
            // For implicit mappings, this is likely a DTO-only field
            if (info.isExplicitMapping()) {
                info.setError("Field '" + targetFieldName + "' not found in entity " + targetEntity.getName());
            } else {
                // This is a DTO-only field, not an error
                info.setDtoOnlyField(true);
            }
            return info;
        }

        info.setEntityField(entityField);
        info.setTargetEntity(targetEntity);

        // Check type compatibility
        if (!areTypesCompatible(dtoField.getType(), entityField.getType())) {
            info.setWarning("Type mismatch: DTO has " + dtoField.getType().getPresentableText() +
                    " but entity has " + entityField.getType().getPresentableText());
        }

        // Collect validations from entity field
        List<ValidationAnnotationInfo> entityValidations = collectValidationAnnotations(entityField);

        // Collect validations from DTO field
        List<ValidationAnnotationInfo> dtoValidations = collectValidationAnnotations(dtoField);

        // Determine inherited vs overridden validations
        for (ValidationAnnotationInfo entityValidation : entityValidations) {
            if (isExistenceValidation(entityValidation.getQualifiedName())) {
                // Skip existence validations - not inherited
                continue;
            }

            boolean isOverridden = dtoValidations.stream()
                    .anyMatch(dtoVal -> isSameValidationType(entityValidation, dtoVal));

            if (isOverridden) {
                info.addOverriddenValidation(entityValidation);
            } else {
                info.addInheritedValidation(entityValidation);
            }
        }

        // Add DTO-only validations
        for (ValidationAnnotationInfo dtoValidation : dtoValidations) {
            info.addDtoValidation(dtoValidation);
        }

        return info;
    }

    /**
     * Collects all validation annotations from a field.
     */
    @NotNull
    public List<ValidationAnnotationInfo> collectValidationAnnotations(@NotNull PsiField field) {
        List<ValidationAnnotationInfo> validations = new ArrayList<>();

        for (PsiAnnotation annotation : field.getAnnotations()) {
            String qualifiedName = annotation.getQualifiedName();
            if (qualifiedName != null && VALIDATION_ANNOTATIONS.contains(qualifiedName)) {
                ValidationAnnotationInfo info = new ValidationAnnotationInfo(annotation);
                info.setQualifiedName(qualifiedName);
                info.setSimpleName(getSimpleName(qualifiedName));
                info.setParameters(extractAnnotationParameters(annotation));
                validations.add(info);
            }
        }

        return validations;
    }

    /**
     * Extracts parameters from an annotation.
     */
    @NotNull
    private Map<String, String> extractAnnotationParameters(@NotNull PsiAnnotation annotation) {
        Map<String, String> parameters = new HashMap<>();

        PsiAnnotationParameterList parameterList = annotation.getParameterList();
        for (PsiNameValuePair pair : parameterList.getAttributes()) {
            String name = pair.getAttributeName();
            PsiAnnotationMemberValue value = pair.getValue();

            if (name == null) name = "value";
            if (value != null) {
                parameters.put(name, value.getText());
            }
        }

        return parameters;
    }

    /**
     * Gets the entity class from @InheritValidation annotation.
     */
    @Nullable
    private PsiClass getEntityClassFromAnnotation(@NotNull PsiAnnotation annotation) {
        PsiAnnotationMemberValue entityValue = annotation.findAttributeValue("entity");
        if (entityValue instanceof PsiClassObjectAccessExpression) {
            PsiTypeElement typeElement = ((PsiClassObjectAccessExpression) entityValue).getOperand();
            PsiType type = typeElement.getType();
            return PsiTypesUtil.getPsiClass(type);
        }
        return null;
    }

    /**
     * Gets the entity class from @FieldEntity annotation.
     */
    @Nullable
    private PsiClass getEntityClassFromFieldEntity(@NotNull PsiAnnotation annotation) {
        PsiAnnotationMemberValue value = annotation.findAttributeValue("value");
        if (value instanceof PsiClassObjectAccessExpression) {
            PsiTypeElement typeElement = ((PsiClassObjectAccessExpression) value).getOperand();
            PsiType type = typeElement.getType();
            PsiClass psiClass = PsiTypesUtil.getPsiClass(type);

            // Check if it's void.class (default value)
            if (psiClass != null && "java.lang.Void".equals(psiClass.getQualifiedName())) {
                return null;
            }
            return psiClass;
        }
        return null;
    }

    /**
     * Gets the field name from @FieldEntity annotation.
     */
    @Nullable
    private String getFieldNameFromFieldEntity(@NotNull PsiAnnotation annotation) {
        PsiAnnotationMemberValue fieldValue = annotation.findAttributeValue("field");
        if (fieldValue instanceof PsiLiteralExpression) {
            Object value = ((PsiLiteralExpression) fieldValue).getValue();
            return value instanceof String ? (String) value : null;
        }
        return null;
    }

    /**
     * Checks if two types are compatible for validation inheritance.
     */
    private boolean areTypesCompatible(@NotNull PsiType dtoType, @NotNull PsiType entityType) {
        // Direct equality
        if (dtoType.equals(entityType)) {
            return true;
        }

        // Handle primitive/wrapper compatibility
        if (isPrimitiveWrapperPair(dtoType, entityType)) {
            return true;
        }

        // Assignability check
        return dtoType.isAssignableFrom(entityType) || entityType.isAssignableFrom(dtoType);
    }

    private boolean isPrimitiveWrapperPair(@NotNull PsiType type1, @NotNull PsiType type2) {
        if (type1 instanceof PsiPrimitiveType && type2 instanceof PsiClassType) {
            PsiPrimitiveType primitive = (PsiPrimitiveType) type1;
            return primitive.getBoxedTypeName().equals(type2.getCanonicalText());
        }
        if (type2 instanceof PsiPrimitiveType && type1 instanceof PsiClassType) {
            PsiPrimitiveType primitive = (PsiPrimitiveType) type2;
            return primitive.getBoxedTypeName().equals(type1.getCanonicalText());
        }
        return false;
    }

    private boolean shouldSkipField(@NotNull PsiField field) {
        PsiModifierList modifierList = field.getModifierList();
        if (modifierList == null) return false;

        return modifierList.hasModifierProperty(PsiModifier.STATIC) ||
                modifierList.hasModifierProperty(PsiModifier.FINAL) ||
                modifierList.hasModifierProperty(PsiModifier.TRANSIENT) ||
                field.getName().startsWith("$");
    }

    private boolean isExistenceValidation(@NotNull String qualifiedName) {
        return EXISTENCE_VALIDATIONS.contains(qualifiedName);
    }

    private boolean isSameValidationType(@NotNull ValidationAnnotationInfo val1,
                                         @NotNull ValidationAnnotationInfo val2) {
        return val1.getSimpleName().equals(val2.getSimpleName());
    }

    private String getSimpleName(@NotNull String qualifiedName) {
        int lastDot = qualifiedName.lastIndexOf('.');
        return lastDot >= 0 ? qualifiedName.substring(lastDot + 1) : qualifiedName;
    }

    // Data classes

    public static class DtoValidationInfo {
        private final PsiClass dtoClass;
        private final PsiClass entityClass;
        private final List<FieldValidationInfo> fieldInfos = new ArrayList<>();

        public DtoValidationInfo(@NotNull PsiClass dtoClass, @NotNull PsiClass entityClass) {
            this.dtoClass = dtoClass;
            this.entityClass = entityClass;
        }

        public void addFieldInfo(@NotNull FieldValidationInfo info) {
            fieldInfos.add(info);
        }

        // Getters
        public PsiClass getDtoClass() {
            return dtoClass;
        }

        public PsiClass getEntityClass() {
            return entityClass;
        }

        public List<FieldValidationInfo> getFieldInfos() {
            return fieldInfos;
        }
    }

    public static class FieldValidationInfo {
        private final PsiField dtoField;
        private PsiField entityField;
        private PsiClass targetEntity;
        private boolean explicitMapping;
        private boolean dtoOnlyField;  // New field to indicate DTO-only fields
        private String error;
        private String warning;

        private final List<ValidationAnnotationInfo> inheritedValidations = new ArrayList<>();
        private final List<ValidationAnnotationInfo> overriddenValidations = new ArrayList<>();
        private final List<ValidationAnnotationInfo> dtoValidations = new ArrayList<>();

        public FieldValidationInfo(@NotNull PsiField dtoField) {
            this.dtoField = dtoField;
            this.dtoOnlyField = false;
        }

        public void addInheritedValidation(@NotNull ValidationAnnotationInfo validation) {
            inheritedValidations.add(validation);
        }

        public void addOverriddenValidation(@NotNull ValidationAnnotationInfo validation) {
            overriddenValidations.add(validation);
        }

        public void addDtoValidation(@NotNull ValidationAnnotationInfo validation) {
            dtoValidations.add(validation);
        }

        public boolean hasInheritedValidations() {
            return !inheritedValidations.isEmpty();
        }

        public boolean hasOverriddenValidations() {
            return !overriddenValidations.isEmpty();
        }

        public boolean hasError() {
            return error != null;
        }

        public boolean hasWarning() {
            return warning != null;
        }

        public boolean isDtoOnlyField() {
            return dtoOnlyField;
        }

        // Getters and setters
        public PsiField getDtoField() {
            return dtoField;
        }

        public PsiField getEntityField() {
            return entityField;
        }

        public void setEntityField(PsiField field) {
            this.entityField = field;
        }

        public PsiClass getTargetEntity() {
            return targetEntity;
        }

        public void setTargetEntity(PsiClass entity) {
            this.targetEntity = entity;
        }

        public boolean isExplicitMapping() {
            return explicitMapping;
        }

        public void setExplicitMapping(boolean explicit) {
            this.explicitMapping = explicit;
        }

        public boolean isDtoOnly() {
            return dtoOnlyField;
        }

        public void setDtoOnlyField(boolean dtoOnly) {
            this.dtoOnlyField = dtoOnly;
        }

        public String getError() {
            return error;
        }

        public void setError(String error) {
            this.error = error;
        }

        public String getWarning() {
            return warning;
        }

        public void setWarning(String warning) {
            this.warning = warning;
        }

        public List<ValidationAnnotationInfo> getInheritedValidations() {
            return inheritedValidations;
        }

        public List<ValidationAnnotationInfo> getOverriddenValidations() {
            return overriddenValidations;
        }

        public List<ValidationAnnotationInfo> getDtoValidations() {
            return dtoValidations;
        }
    }

    public static class ValidationAnnotationInfo {
        private final PsiAnnotation annotation;
        private String qualifiedName;
        private String simpleName;
        private Map<String, String> parameters = new HashMap<>();

        public ValidationAnnotationInfo(@NotNull PsiAnnotation annotation) {
            this.annotation = annotation;
        }

        public String getDisplayText() {
            return getDisplayText(false);
        }

        /**
         * Gets the display text for this validation annotation.
         *
         * @param simplified If true, shows simplified format without quotes and with cleaner parameter display
         */
        public String getDisplayText(boolean simplified) {
            StringBuilder sb = new StringBuilder("@").append(simpleName);

            if (!parameters.isEmpty()) {
                sb.append("(");
                sb.append(parameters.entrySet().stream()
                        .map(e -> {
                            String key = e.getKey();
                            String value = e.getValue();

                            if (simplified) {
                                // Remove quotes from string values for cleaner display
                                if (value.startsWith("\"") && value.endsWith("\"")) {
                                    value = value.substring(1, value.length() - 1);
                                }
                                // Shorten long regex patterns
                                if ("regexp".equals(key) && value.length() > 30) {
                                    value = value.substring(0, 27) + "...";
                                }
                            }

                            return "value".equals(key) ? value : key + "=" + value;
                        })
                        .collect(Collectors.joining(", ")));
                sb.append(")");
            }

            return sb.toString();
        }

        // Getters and setters
        public PsiAnnotation getAnnotation() {
            return annotation;
        }

        public String getQualifiedName() {
            return qualifiedName;
        }

        public void setQualifiedName(String name) {
            this.qualifiedName = name;
        }

        public String getSimpleName() {
            return simpleName;
        }

        public void setSimpleName(String name) {
            this.simpleName = name;
        }

        public Map<String, String> getParameters() {
            return parameters;
        }

        public void setParameters(Map<String, String> params) {
            this.parameters = params;
        }
    }
}