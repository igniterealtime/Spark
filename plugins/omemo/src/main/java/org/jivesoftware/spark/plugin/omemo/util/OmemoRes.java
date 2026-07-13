package org.jivesoftware.spark.plugin.omemo.util;

import javax.swing.*;
import java.text.MessageFormat;
import java.util.Objects;
import java.util.PropertyResourceBundle;
import java.util.ResourceBundle;

public class OmemoRes {
        private static final PropertyResourceBundle prb = (PropertyResourceBundle) ResourceBundle.getBundle("i18n/omemo_i18n");
        private static final ClassLoader cl = OmemoRes.class.getClassLoader();
        public static final ImageIcon PLUGIN_ICON = getImageIcon("omemo/omemo.png");

        public static String getString(String propertyName) {
            try {
                return prb.getString(propertyName);
            } catch (Exception e) {
                return propertyName;
            }
        }

        public static String getString(String propertyName, Object... obj) {
            try {
                String str = prb.getString(propertyName);
                return MessageFormat.format(str, obj);
            } catch (Exception e) {
                return propertyName;
            }
        }

        private static ImageIcon getImageIcon(String icon) {
            return new ImageIcon(Objects.requireNonNull(cl.getResource(icon)));
        }
    }
