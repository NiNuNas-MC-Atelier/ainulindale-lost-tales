package com.ninuna.losttales.config;

import java.util.Map;
import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

// A config file only holds each option's value, and Forge takes the read value as the default too.
// So the definitions are read once against no file while the fields hold the shipped values, and
// #apply adds them to any configuration.
public final class LostTalesConfigDefinitions {
    private LostTalesConfigDefinitions() {}

    public static void apply(Configuration definitions, Configuration target) {
        if (definitions == null || target == null) {
            return;
        }
        for (String name : definitions.getCategoryNames()) {
            if (!target.hasCategory(name)) {
                continue;
            }
            ConfigCategory defined = definitions.getCategory(name);
            ConfigCategory held = target.getCategory(name);
            for (Map.Entry<String, Property> entry : defined.getValues().entrySet()) {
                Property property = held.get(entry.getKey());
                if (property != null) {
                    dress(property, entry.getValue());
                }
            }
        }
    }

    public static double[] bounds(Configuration definitions, String category,
                                  String key) {
        if (definitions == null || category == null || key == null
                || !definitions.hasCategory(category)) {
            return null;
        }
        Property property = definitions.getCategory(category).get(key);
        if (property == null || property.getMinValue() == null
                || property.getMaxValue() == null) {
            return null;
        }
        try {
            double min = Double.parseDouble(property.getMinValue());
            double max = Double.parseDouble(property.getMaxValue());
            return min <= max ? new double[] {min, max} : null;
        } catch (NumberFormatException unstated) {
            return null;
        }
    }

    private static void dress(Property property, Property definition) {
        if (property.getType() != definition.getType()
                || property.isList() != definition.isList()) {
            return;
        }
        if (definition.isList()) {
            property.setDefaultValues(definition.getDefaults());
        } else {
            property.setDefaultValue(definition.getDefault());
        }
        if (definition.comment != null && definition.comment.length() > 0) {
            property.comment = definition.comment;
        }
        property.setLanguageKey(definition.getLanguageKey());
        String[] words = definition.getValidValues();
        if (words != null && words.length > 0) {
            property.setValidValues(words);
        }
        try {
            if (definition.getType() == Property.Type.INTEGER) {
                property.setMinValue(Integer.parseInt(definition.getMinValue()));
                property.setMaxValue(Integer.parseInt(definition.getMaxValue()));
            } else if (definition.getType() == Property.Type.DOUBLE) {
                property.setMinValue(Double.parseDouble(definition.getMinValue()));
                property.setMaxValue(Double.parseDouble(definition.getMaxValue()));
            }
        } catch (NumberFormatException unstated) {
            // An unstated bound leaves the option unbounded.
        }
    }
}
