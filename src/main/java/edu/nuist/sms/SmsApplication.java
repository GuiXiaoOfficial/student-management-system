package edu.nuist.sms;

import edu.nuist.sms.ui.MainFrame;

import javax.swing.SwingUtilities;

public final class SmsApplication {
    private SmsApplication() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new MainFrame().setVisible(true));
    }
}
