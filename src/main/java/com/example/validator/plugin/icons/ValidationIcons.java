package com.example.validator.plugin.icons;

import com.intellij.icons.AllIcons;

import javax.swing.*;

/**
 * Icons used throughout the Validation Inheritance plugin.
 * Uses a combination of built-in IntelliJ icons and custom icons.
 */
public class ValidationIcons {

    // Main plugin icon
    public static final Icon MAIN_ICON = AllIcons.Nodes.DataSchema;

    // Gutter icons for different validation states
    public static final Icon INHERIT_ICON = AllIcons.Gutter.ImplementedMethod;  // Green arrow down
    public static final Icon OVERRIDE_ICON = AllIcons.Gutter.OverridingMethod;  // Orange arrow up
    public static final Icon ERROR_ICON = AllIcons.General.Error;  // Red X
    public static final Icon WARNING_ICON = AllIcons.General.Warning;  // Yellow triangle

    // Action icons
    public static final Icon NAVIGATE_ICON = AllIcons.Actions.NextOccurence;
    public static final Icon VALIDATION_ICON = AllIcons.Nodes.DataSchema;
    public static final Icon FIELD_ICON = AllIcons.Nodes.Field;
    public static final Icon ENTITY_ICON = AllIcons.Nodes.Class;
    public static final Icon DTO_ICON = AllIcons.Nodes.Interface;

    // Status icons
    public static final Icon VALID_ICON = AllIcons.General.InspectionsOK;
    public static final Icon INVALID_ICON = AllIcons.General.InspectionsError;
    public static final Icon INFO_ICON = AllIcons.General.Information;

    // Documentation icons
    public static final Icon INHERITED_DOC = AllIcons.Nodes.CopyOfFolder;
    public static final Icon OVERRIDDEN_DOC = AllIcons.Actions.SplitVertically;

    // Quick fix icons
    public static final Icon QUICK_FIX = AllIcons.Actions.QuickfixBulb;
    public static final Icon INTENTION = AllIcons.Actions.IntentionBulb;

    // Custom icon loader for loading custom SVG icons if needed
    static {
        // Load custom icons from resources if they exist
        try {
            // Example: CUSTOM_ICON = IconLoader.getIcon("/icons/custom.svg", ValidationIcons.class);
        } catch (Exception e) {
            // Fallback to default icons if custom icons are not available
        }
    }

    /**
     * Gets an appropriate icon based on validation status.
     */
    public static Icon getValidationStatusIcon(boolean hasInherited, boolean hasOverridden, boolean hasError) {
        if (hasError) {
            return ERROR_ICON;
        } else if (hasOverridden) {
            return OVERRIDE_ICON;
        } else if (hasInherited) {
            return INHERIT_ICON;
        } else {
            return FIELD_ICON;
        }
    }

    /**
     * Gets a composite icon for showing multiple states.
     */
    public static Icon getCompositeIcon(Icon base, Icon overlay) {
        // In a real implementation, this would overlay icons
        // For now, just return the base icon
        return base;
    }

    private ValidationIcons() {
        // Utility class
    }
}