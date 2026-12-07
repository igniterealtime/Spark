/**
 * Copyright (C) 2004-2011 Jive Software. All rights reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.jivesoftware.spark.roar.gui;

import org.jivesoftware.spark.component.VerticalFlowLayout;
import org.jivesoftware.spark.roar.RoarProperties;
import org.jivesoftware.spark.roar.RoarResources;
import org.jivesoftware.spark.roar.displaytype.RoarDisplayType;
import org.jivesoftware.spark.util.ColorPick;

import javax.swing.*;
import javax.swing.event.ChangeEvent;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;

import static java.awt.GridBagConstraints.BOTH;
import static java.awt.GridBagConstraints.NORTHWEST;
import static org.jivesoftware.spark.roar.gui.RoarPreferencePanel.ColorTypes.*;

/**
 * Super Awesome Preference Panel
 *
 * @author Wolf Posdorfer
 */
public class RoarPreferencePanel extends JPanel {
    private final JTextField _duration;
    private final JLabel lblAmount = new JLabel(RoarResources.getString("roar.amount"));
    private final JTextField _amount;
    private final JCheckBox _enabledCheckbox;
    private final JComboBox<String> _typeList;
    private final JList<ColorTypes> _singleColorList;
    private final ColorPick _singleColorPicker;
    private final JLabel lblWarning = new JLabel("<html>placeholder :-)</html>");
    private final JLabel lblLocation = new JLabel(RoarResources.getString("roar.location"));

    private final EnumMap<ColorTypes, Color> _colormap = new EnumMap<>(ColorTypes.class);
    private final HashMap<String, Object> _components = new HashMap<>();

    private final Insets INSETS = new Insets(5, 5, 5, 5);
    private final JLabel lblDuration = new JLabel(RoarResources.getString("roar.duration"));
    private final JLabel lblDurration = new JLabel(RoarResources.getString("roar.duration"));

    public RoarPreferencePanel() {
        for (ColorTypes e : ColorTypes.values()) {
            _colormap.put(e, Color.BLACK);
        }
        setLayout(new BorderLayout());

        _duration = new JTextField();
        _amount = new JTextField();
        _enabledCheckbox = new JCheckBox(RoarResources.getString("roar.enabled"));

        _singleColorPicker = new ColorPick(false);
        _singleColorPicker.addChangeListener(this::stateChangedSingleColorPicker);

        DefaultListModel<ColorTypes> listModel = new DefaultListModel<>();
        listModel.addElement(BACKGROUNDCOLOR);
        listModel.addElement(HEADERCOLOR);
        listModel.addElement(TEXTCOLOR);
        _singleColorList = new JList<>(listModel);

        List<RoarDisplayType> roarDisplayTypes = RoarProperties.getInstance().getDisplayTypes();
        String[] _typelistdata = new String[roarDisplayTypes.size()];
        for (int i = 0; i < roarDisplayTypes.size(); i++) {
            _typelistdata[i] = roarDisplayTypes.get(i).getLocalizedName();
        }

        _typeList = new JComboBox<>(_typelistdata);
        _typeList.addActionListener(e -> {
            updateWarningLabel(getDisplayTypeClass().getWarningMessage());

            switch (_typeList.getSelectedIndex()) {
                case 2:
                    _amount.setEnabled(false);
                    _singleColorList.setEnabled(false);
                    _singleColorPicker.setEnabled(false);
                    _duration.setEnabled(true);
                    break;
                case 3:
                    _amount.setEnabled(false);
                    _singleColorList.setEnabled(false);
                    _singleColorPicker.setEnabled(false);
                    _duration.setEnabled(false);
                    break;
                default:
                    _amount.setEnabled(true);
                    _singleColorList.setEnabled(true);
                    _singleColorPicker.setEnabled(true);
                    _duration.setEnabled(true);
                    break;
            }
        });

        add(makeGeneralSettingsPanel());
        _singleColorList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                colorListMouseClicked(e);
            }
        });
    }

    private JComponent makeGeneralSettingsPanel() {
        JPanel generalPanel = new JPanel();
        generalPanel.setLayout(new GridBagLayout());
        generalPanel.setBorder(BorderFactory.createTitledBorder(RoarResources.getString("roar.settings")));

        int row = 0;
        generalPanel.add(_enabledCheckbox, new GridBagConstraints(0, row, 1, 1, 0, 0, NORTHWEST, BOTH, INSETS, 0, 0));

        row++;
        generalPanel.add(lblAmount, new GridBagConstraints(0, row, 1, 1, 0, 0, NORTHWEST, BOTH, INSETS, 0, 0));
        generalPanel.add(_amount, new GridBagConstraints(1, row, 1, 1, 1, 0, NORTHWEST, BOTH, INSETS, 0, 0));

        row++;
        generalPanel.add(lblLocation, new GridBagConstraints(0, row, 1, 1, 0, 0, NORTHWEST, BOTH, INSETS, 0, 0));
        generalPanel.add(_typeList, new GridBagConstraints(1, row, 1, 1, 0.8, 0, NORTHWEST, BOTH, INSETS, 0, 0));

        row++;
        generalPanel.add(lblWarning, new GridBagConstraints(1, row, 1, 1, 1, 0, NORTHWEST, BOTH, INSETS, 0, 0));
        row++;
        generalPanel.add(_singleColorList, new GridBagConstraints(0, row, 1, 1, 0, 0, NORTHWEST, BOTH, INSETS, 0, 0));
        generalPanel.add(_singleColorPicker, new GridBagConstraints(1, row, 1, 1, 1, 0, NORTHWEST, BOTH, INSETS, 0, 0));

        _components.put("label.warning", lblWarning);

        JPanel panel = new JPanel(new VerticalFlowLayout());
        panel.add(generalPanel);
        panel.add(makeSinglePanel());
        panel.add(makeGroupChatPanel());

        return new JScrollPane(panel);
    }

    private JPanel makeSinglePanel() {
        JPanel singlePanel = new JPanel();
        singlePanel.setLayout(new GridBagLayout());
        singlePanel.setBorder(BorderFactory.createTitledBorder(RoarResources.getString("roar.single")));
        JCheckBox disableSingle = new JCheckBox(RoarResources.getString("roar.single.disable"));

        // row
        int row = 0;
        singlePanel.add(lblDuration, new GridBagConstraints(0, row, 1, 1, 0, 0, NORTHWEST, BOTH, INSETS, 0, 0));
        singlePanel.add(_duration, new GridBagConstraints(1, row, 1, 1, 1, 0, NORTHWEST, BOTH, INSETS, 0, 0));

        row++;
        singlePanel.add(disableSingle, new GridBagConstraints(0, row, 1, 1, 0, 0, NORTHWEST, BOTH, INSETS, 0, 0));

        _components.put("roar.disable.single", disableSingle);
        return singlePanel;
    }

    private JPanel makeGroupChatPanel() {
        JPanel groupPanel = new JPanel();
        groupPanel.setLayout(new GridBagLayout());
        groupPanel.setBorder(BorderFactory.createTitledBorder(RoarResources.getString("roar.group")));

        final JCheckBox enableDifferentGroup = new JCheckBox(RoarResources.getString("roar.group.different"));
        JCheckBox disableGroup = new JCheckBox(RoarResources.getString("roar.group.disable"));
        JTextField durationGroup = new JTextField();

        enableDifferentGroup.addActionListener(e -> toggleDifferentSettingsForGroup(enableDifferentGroup.isSelected()));

        int row = 0;
        groupPanel.add(enableDifferentGroup, new GridBagConstraints(0, row, 1, 1, 0, 0, NORTHWEST, BOTH, INSETS, 0, 0));

        row++;
        groupPanel.add(lblDurration, new GridBagConstraints(0, row, 1, 1, 0, 0, NORTHWEST, BOTH, INSETS, 0, 0));
        groupPanel.add(durationGroup, new GridBagConstraints(1, row, 1, 1, 1, 0, NORTHWEST, BOTH, INSETS, 0, 0));

        row++;
        groupPanel.add(disableGroup, new GridBagConstraints(0, row, 1, 1, 0, 0, NORTHWEST, BOTH, INSETS, 0, 0));

        _components.put("group.different.enabled", enableDifferentGroup);
        _components.put("group.duration", durationGroup);
        _components.put("group.disable", disableGroup);

        return groupPanel;
    }

    public void initializeValues() {
        RoarProperties props = RoarProperties.getInstance();

        _enabledCheckbox.setSelected(props.getShowingPopups());
        _amount.setText("" + props.getMaximumPopups());
        setDisplayType(props.getDisplayType());

        setColor(BACKGROUNDCOLOR, props.getBackgroundColor());
        setColor(BACKGROUNDCOLOR_GROUP, props.getColor(RoarProperties.BACKGROUNDCOLOR_GROUP, props.getBackgroundColor()));
        setColor(HEADERCOLOR, props.getHeaderColor());
        setColor(HEADERCOLOR_GROUP, props.getColor(RoarProperties.HEADERCOLOR_GROUP, props.getHeaderColor()));
        setColor(TEXTCOLOR, props.getTextColor());
        setColor(TEXTCOLOR_GROUP, props.getColor(RoarProperties.TEXTCOLOR_GROUP, props.getTextColor()));

        retrieveComponent("roar.disable.single", JCheckBox.class).setSelected(props.getBoolean("roar.disable.single", false));
        _duration.setText("" + props.getDuration());
        retrieveComponent("group.duration", JTextField.class).setText("" + props.getDuration("group.duration"));

        retrieveComponent("group.disable", JCheckBox.class).setSelected(props.getBoolean("group.disable", false));

        boolean group_different_enabled = props.getBoolean("group.different.enabled", false);
        retrieveComponent("group.different.enabled", JCheckBox.class).setSelected(group_different_enabled);
        toggleDifferentSettingsForGroup(group_different_enabled);
    }

    public void storeValues() {
        RoarProperties props = RoarProperties.getInstance();
        props.setShowingPopups(_enabledCheckbox.isSelected());
        props.setDisplayType(getDisplayType());
        props.setMaximumPopups(getAmount());

        props.setDuration(getDuration());
        props.setDuration("group.duration", getIntFromTextField("group.duration"));

        props.setBackgroundColor(getColor(BACKGROUNDCOLOR));
        props.setColor(RoarProperties.BACKGROUNDCOLOR_GROUP, getColor(BACKGROUNDCOLOR_GROUP));
        props.setTextColor(getColor(TEXTCOLOR));
        props.setColor(RoarProperties.TEXTCOLOR_GROUP, getColor(TEXTCOLOR_GROUP));
        props.setHeaderColor(getColor(HEADERCOLOR));
        props.setColor(RoarProperties.HEADERCOLOR_GROUP, getColor(HEADERCOLOR_GROUP));

        props.setBoolean("roar.disable.single", retrieveComponent("roar.disable.single", JCheckBox.class).isSelected());
        props.setBoolean("group.different.enabled", retrieveComponent("group.different.enabled", JCheckBox.class).isSelected());
        props.setBoolean("group.disable", retrieveComponent("group.disable", JCheckBox.class).isSelected());

        props.save();
    }

    @SuppressWarnings("unchecked")
    private <K> K retrieveComponent(String key, Class<K> classs) {
        return (K) _components.get(key);
    }

    private int getIntFromTextField(String key) {
        JTextField field = retrieveComponent(key, JTextField.class);
        try {
            return Integer.parseInt(field.getText());
        } catch (Exception e) {
            return 3000;
        }
    }

    /**
     * returns the popup duration
     */
    public int getDuration() {
        try {
            return Integer.parseInt(_duration.getText());
        } catch (Exception e) {
            return 3000;
        }
    }

    /**
     * Amount of Windows on Screen
     */
    public int getAmount() {
        return Integer.parseInt(_amount.getText());
    }

    public Color getColor(ColorTypes type) {
        return _colormap.get(type);
    }

    public void setColor(ColorTypes type, Color color) {
        _colormap.put(type, color);
    }

    private void colorListMouseClicked(MouseEvent e) {
        if (e.getSource() == _singleColorList) {
            ColorTypes key = _singleColorList.getSelectedValue();
            _singleColorPicker.setColor(_colormap.get(key));
        }
    }

    public void updateWarningLabel(String text) {
        retrieveComponent("label.warning", JLabel.class).setText("<html>" + text + "</html>");
    }

    public RoarDisplayType getDisplayTypeClass() {
        String o = (String) _typeList.getSelectedItem();
        for (RoarDisplayType type : RoarProperties.getInstance().getDisplayTypes()) {
            if (type.getLocalizedName().equals(o)) {
                return type;
            }
        }
        return RoarProperties.getInstance().getDisplayTypes().get(0);
        // topright is default
    }

    public String getDisplayType() {
        return getDisplayTypeClass().getName();
    }

    public void setDisplayType(String t) {
        for (RoarDisplayType type : RoarProperties.getInstance().getDisplayTypes()) {
            if (type.getName().equals(t)) {
                _typeList.setSelectedItem(type.getLocalizedName());
                updateWarningLabel(type.getWarningMessage());
                return;
            }
        }
    }

    private void toggleDifferentSettingsForGroup(boolean isSelected) {
        DefaultListModel<ColorTypes> model = (DefaultListModel<ColorTypes>) _singleColorList.getModel();
        JTextField duration = retrieveComponent("group.duration", JTextField.class);
        if (isSelected) {
            if (!model.contains(BACKGROUNDCOLOR_GROUP)) {
                model.addElement(BACKGROUNDCOLOR_GROUP);
                model.addElement(HEADERCOLOR_GROUP);
                model.addElement(TEXTCOLOR_GROUP);
            }
            duration.setEnabled(true);
        } else {
            model.removeElement(BACKGROUNDCOLOR_GROUP);
            model.removeElement(HEADERCOLOR_GROUP);
            model.removeElement(TEXTCOLOR_GROUP);
            duration.setEnabled(false);
            duration.setText(_duration.getText());
        }
    }

    private void stateChangedSingleColorPicker(ChangeEvent e) {
        if (e.getSource() instanceof JSlider) {
            _colormap.put(_singleColorList.getSelectedValue(), _singleColorPicker.getColor());
        }
    }

    public enum ColorTypes {
        BACKGROUNDCOLOR(RoarResources.getString("roar.background")),
        HEADERCOLOR(RoarResources.getString("roar.header")),
        TEXTCOLOR(RoarResources.getString("roar.text")),

        BACKGROUNDCOLOR_GROUP(RoarResources.getString("roar.background.group")),
        HEADERCOLOR_GROUP(RoarResources.getString("roar.header.group")),
        TEXTCOLOR_GROUP(RoarResources.getString("roar.text.group"));


        private final String string;

        ColorTypes(String c) {
            string = c;
        }

        public String toString() {
            return string;
        }
    }

}
