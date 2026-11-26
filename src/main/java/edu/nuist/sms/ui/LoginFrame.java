package edu.nuist.sms.ui;

import edu.nuist.sms.service.SmsServices;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

public final class LoginFrame extends JFrame {
    private final SmsServices services;
    private final JTextField username = new JTextField(24);
    private final JPasswordField password = new JPasswordField(24);
    private final JLabel status = new JLabel(" ");
    private final JButton submit;
    private final boolean setup;

    public static void open(boolean setup, String notice) {
        new LoginFrame(SmsServices.connect(), setup, notice).setVisible(true);
    }

    LoginFrame(SmsServices services, boolean setup, String notice) {
        super(setup ? "初始化管理员" : "学生管理系统登录");
        this.services = services;
        this.setup = setup;
        submit = new JButton(setup ? "创建管理员" : "登录");
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JLabel usernameLabel = new JLabel("用户名");
        usernameLabel.setLabelFor(username);
        JLabel passwordLabel = new JLabel("密码");
        passwordLabel.setLabelFor(password);
        JPanel fields = new JPanel(new GridLayout(0, 2, 8, 8));
        fields.add(usernameLabel);
        fields.add(username);
        fields.add(passwordLabel);
        fields.add(password);

        status.setText(notice.isBlank() ? " " : notice);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.TRAILING, 0, 0));
        actions.add(submit);
        JPanel content = new JPanel(new BorderLayout(0, 10));
        content.setBorder(BorderFactory.createEmptyBorder(15, 16, 15, 16));
        content.add(fields, BorderLayout.NORTH);
        content.add(status, BorderLayout.CENTER);
        content.add(actions, BorderLayout.SOUTH);
        setContentPane(content);
        submit.addActionListener(event -> authenticate());
        getRootPane().setDefaultButton(submit);
        pack();
        setSize(Math.max(getWidth(), 510), getHeight());
        setLocationRelativeTo(null);
    }

    private void authenticate() {
        String name = username.getText();
        char[] secret = password.getPassword();
        password.setText("");
        username.setEnabled(false);
        password.setEnabled(false);
        submit.setEnabled(false);
        status.setText(setup ? "正在创建账号…" : "正在验证…");
        SwingTasks.submit(() -> {
            if (setup) {
                SmsServices.initializeAdministrator(name, secret);
            } else {
                services.auth().login(name, secret);
            }
            return null;
        }, unused -> {
            if (!isDisplayable()) {
                services.auth().logout();
                return;
            }
            dispose();
            if (setup) {
                open(false, "管理员已创建，请登录。");
            } else {
                new MainFrame(services).setVisible(true);
            }
        }, message -> {
            status.setText(message);
            username.setEnabled(true);
            password.setEnabled(true);
            submit.setEnabled(true);
            password.requestFocusInWindow();
        });
    }
}
