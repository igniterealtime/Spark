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
 * handles Popups in the upper right corner and stacking downwards
 *
 * @author Wolf Posdorfer
 */
public class TopRight implements RoarDisplayType {
    private final Dimension _screenSize;
    private final int WIDTH = RoarPanel.WIDTH;
    private final int HEIGHT = RoarPanel.HEIGHT;
    private final Action _customaction;
    private int _lastUsedXpos;
    private int _lastUsedYpos;
    private int _amount;

    public TopRight() {
        _screenSize = Toolkit.getDefaultToolkit().getScreenSize();

        _lastUsedXpos = _screenSize.width - 5;
        _lastUsedYpos = 5;
        _amount = 0;

        _customaction = new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                ChatFrame chatFrame = SparkManager.getChatManager().getChatContainer().getChatFrame();
                chatFrame.setState(Frame.NORMAL);
                chatFrame.setVisible(true);
            }
        };
    }

    @Override
    public void messageReceived(ChatRoom room, Message message, PropertyBundle property) {
        RoarProperties props = RoarProperties.getInstance();
        if (props.getShowingPopups() && (_amount < props.getMaximumPopups() || props.getMaximumPopups() == 0)) {
            ImageIcon icon = SparkRes.getImageIcon(SparkRes.Icon.SPARK_IMAGE_32x32);
            String nickname = RoarPopupHelper.getNickname(room, message);
            RoarPanel.popupWindow(this, icon, nickname, message.getBody(), _lastUsedXpos, _lastUsedYpos,
                property.duration, property.backgroundColor, property.headerColor, property.textColor,
                _customaction);

            ++_amount;
            _lastUsedYpos += HEIGHT + 5;
            if (_lastUsedYpos >= _screenSize.height - 90) {
                _lastUsedXpos -= WIDTH + 5;
                _lastUsedYpos = 5;
            }
        }
    }

    @Override
    public void closingRoarPanel(int x, int y) {
        if (_lastUsedYpos > (y - 5)) {
            _lastUsedYpos = y - 5;
        }

        if (_lastUsedXpos < (x + 5)) {
            _lastUsedXpos = x + WIDTH + 5;
        }

        --_amount;
        if (_amount == 0) {
            _lastUsedXpos = _screenSize.width - 5;
            _lastUsedYpos = 5;
        }
    }

    @Override
    public String toString() {
        return "TopRight";
    }

    @Override
    public String getName() {
        return "TopRight";
    }

    @Override
    public String getLocalizedName() {
        return RoarResources.getString("roar.display.topright");
    }

    @Override
    public String getWarningMessage() {
        return RoarResources.getString("roar.warning.topright");
    }

}
