package org.jivesoftware.spark.roar.displaytype;

import org.jivesoftware.resource.SparkRes;
import org.jivesoftware.smack.packet.Message;
import org.jivesoftware.spark.SparkManager;
import org.jivesoftware.spark.roar.RoarProperties;
import org.jivesoftware.spark.roar.RoarResources;
import org.jivesoftware.spark.roar.gui.RoarPanel;
import org.jivesoftware.spark.ui.ChatFrame;
import org.jivesoftware.spark.ui.ChatRoom;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;

/**
 * handles Popups in the lower right corner and stacking upwards
 *
 * @author Wolf Posdorfer
 */
public class BottomRight implements RoarDisplayType {
    private static final int TASKBAR = 35;
    private final int _defaultX;
    private final int _defaultY;
    private final int WIDTH = RoarPanel.WIDTH;
    private final int HEIGHT = RoarPanel.HEIGHT;
    private final AbstractAction _customaction;
    private int _lastUsedXpos;
    private int _lastUsedYpos;
    private int _amount;

    public BottomRight() {
        Dimension _screenSize = Toolkit.getDefaultToolkit().getScreenSize();

        _lastUsedXpos = _screenSize.width - 5;
        _lastUsedYpos = _screenSize.height - HEIGHT - TASKBAR;

        _defaultX = _lastUsedXpos;
        _defaultY = _lastUsedYpos;

        _amount = 0;

        _customaction = new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                ChatFrame chatFrame = SparkManager.getChatManager().getChatContainer().getChatFrame();
                if (chatFrame != null) {
                    chatFrame.setState(Frame.NORMAL);
                    chatFrame.setVisible(true);
                }
            }
        };
    }

    @Override
    public void messageReceived(ChatRoom room, Message message, PropertyBundle property) {
        RoarProperties props = RoarProperties.getInstance();
        int maxPopups = props.getMaximumPopups();
        if (props.getShowingPopups() && (_amount < maxPopups || maxPopups == 0)) {
            ImageIcon icon = SparkRes.getImageIcon(SparkRes.Icon.SPARK_IMAGE_32x32);
            String nickname = RoarPopupHelper.getNickname(room, message);
            RoarPanel.popupWindow(this, icon, nickname, message.getBody(), _lastUsedXpos, _lastUsedYpos,
                property.duration, property.backgroundColor, property.headerColor, property.textColor,
                _customaction);

            ++_amount;
            _lastUsedYpos -= (HEIGHT + 5);
            if (_lastUsedYpos <= HEIGHT + 5) {
                _lastUsedXpos -= WIDTH + 5;
                _lastUsedYpos = _defaultY;
            }
        }
    }

    @Override
    public void closingRoarPanel(int x, int y) {
        if (_lastUsedYpos < (y + 5 + TASKBAR)) {
            _lastUsedYpos = y - 5;
        }
        if (_lastUsedXpos < (x + 5)) {
            _lastUsedXpos = x + WIDTH + 5;
        }

        if (_lastUsedYpos > _defaultY) {
            _lastUsedYpos = _defaultY;
        }

        --_amount;

        if (_amount <= 0) {
            _amount = 0;
            _lastUsedXpos = _defaultX;
            _lastUsedYpos = _defaultY;
        }
    }

    @Override
    public String toString() {
        return "BottomRight";
    }

    @Override
    public String getName() {
        return "BottomRight";
    }

    @Override
    public String getLocalizedName() {
        return RoarResources.getString("roar.display.bottomright");
    }

    @Override
    public String getWarningMessage() {
        return RoarResources.getString("roar.warning.bottomright");
    }

}
