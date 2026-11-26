package edu.nuist.sms;

import edu.nuist.sms.ui.LoginFrame;

import javax.swing.SwingUtilities;

public final class SmsApplication {
    private SmsApplication() {
    }

    public static void main(String[] args) {
        boolean setup = args.length == 1 && "--init-admin".equals(args[0]);
        SwingUtilities.invokeLater(() -> LoginFrame.open(setup,
                setup ? "仅在数据库尚无管理员时创建首个管理员。" : ""));
    }
}
