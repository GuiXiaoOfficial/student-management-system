package edu.nuist.sms.ui;

import edu.nuist.sms.entity.User;
import edu.nuist.sms.entity.UserRole;
import edu.nuist.sms.service.ServiceException;
import edu.nuist.sms.service.SmsServices;
import edu.nuist.sms.util.PasswordHasher;

import java.awt.GridLayout;
import java.util.List;
import java.util.Objects;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

final class UserManagementPanel extends ManagementPanel<User> {
    private final SmsServices services;
    private final JTextField keyword = new JTextField(20);

    UserManagementPanel(SmsServices services) {
        super("用户账号管理", "用户名", "角色", "关联档案", "状态");
        this.services = services;
        addFilter("用户名", keyword);
        addQueryButton();
        keyword.addActionListener(event -> queryFromInput());
        addRowAction("重置密码", this::resetPassword);
        addRowAction("启用 / 禁用", this::toggleStatus);
    }

    @Override
    void reload(String notice) {
        String name = keyword.getText();
        runQuery(notice + "正在查询账号…", notice + "查询失败。", () -> {
            List<User> users = services.users().search(name);
            return new Results(users, loadProfiles());
        }, result -> showRows(notice, result.users(), user -> new Object[]{
            user.username(), user.role(), result.profiles().label(user), user.enabled() ? "启用" : "禁用"
        }));
    }

    @Override
    void openEditor(User record) {
        runQuery("正在加载可关联档案…", "加载失败。", this::loadProfiles, profiles -> {
            if (isShowing()) {
                showEditor(record, profiles);
            }
        });
    }

    private void showEditor(User record, Profiles profiles) {
        JTextField name = new JTextField(record == null ? "" : record.username(), 22);
        JComboBox<UserRole> roles = new JComboBox<>(UserRole.values());
        roles.setSelectedItem(record == null ? UserRole.STUDENT : record.role());
        JComboBox<Profile> profile = new JComboBox<>();
        profile.setPrototypeDisplayValue(new Profile(0, "示例编号  档案姓名"));
        setOptions(profile, profiles.forRole(currentRole(roles)), record == null ? null : linkedId(record));
        roles.addActionListener(event -> setOptions(profile, profiles.forRole(currentRole(roles)), null));

        JPanel fields = new JPanel(new GridLayout(0, 2, 8, 8));
        addField(fields, "用户名", name);
        addField(fields, "角色", roles);
        addField(fields, "关联档案", profile);
        JPasswordField password = new JPasswordField(22);
        if (record == null) {
            addField(fields, "初始密码（至少 12 个字符）", password);
        }
        EditorDialog.show(this, record == null ? "新增账号" : "编辑账号", fields, () -> {
            String username = name.getText();
            UserRole role = currentRole(roles);
            Long profileId = profile.getSelectedItem() instanceof Profile chosen ? chosen.id() : null;
            Long studentId = role == UserRole.STUDENT ? profileId : null;
            Long teacherId = role == UserRole.TEACHER ? profileId : null;
            if (record == null) {
                char[] secret = takePassword(password);
                return () -> {
                    services.users().create(username, role, studentId, teacherId, secret);
                    return null;
                };
            }
            return () -> {
                services.users().update(record.id(), username, role, studentId, teacherId);
                return null;
            };
        }, () -> reload("保存成功。"));
    }

    private void resetPassword(User user) {
        JPasswordField password = new JPasswordField(22);
        JPanel fields = new JPanel(new GridLayout(0, 1, 0, 8));
        addField(fields, "新密码", password);
        fields.add(new JLabel(PasswordHasher.POLICY));
        EditorDialog.show(this, "重置密码 · " + user.username(), fields, () -> {
            char[] secret = takePassword(password);
            return () -> {
                services.users().resetPassword(user.id(), secret);
                return null;
            };
        }, () -> reload("密码已重置。"));
    }

    private void toggleStatus(User user) {
        boolean enabled = !user.enabled();
        String action = enabled ? "启用" : "禁用";
        int decision = JOptionPane.showConfirmDialog(this, "确定" + action + "账号「" + user.username() + "」吗？",
                action + "账号", JOptionPane.YES_NO_OPTION);
        if (decision == JOptionPane.YES_OPTION) {
            runQuery("正在" + action + "账号…", action + "失败。", () -> {
                services.users().setEnabled(user.id(), enabled);
                return null;
            }, unused -> reload(action + "成功。"));
        }
    }

    @Override
    void remove(User record) {
        confirmAndDelete("账号「" + record.username() + "」", () -> {
            services.users().delete(record.id());
            return null;
        });
    }

    private Profiles loadProfiles() throws ServiceException {
        return new Profiles(
                services.teachers().search("", "").stream()
                        .map(row -> new Profile(row.id(), row.number() + " " + row.name())).toList(),
                services.students().search("", "", null).stream()
                        .map(row -> new Profile(row.id(), row.studentNo() + " " + row.fullName())).toList());
    }

    private static UserRole currentRole(JComboBox<UserRole> roles) {
        return (UserRole) roles.getSelectedItem();
    }

    private static Long linkedId(User user) {
        return switch (user.role()) {
            case ADMIN -> null;
            case STUDENT -> user.studentId();
            case TEACHER -> user.teacherId();
        };
    }

    private static void setOptions(JComboBox<Profile> box, List<Profile> options, Long current) {
        DefaultComboBoxModel<Profile> model = new DefaultComboBoxModel<>();
        model.addAll(options);
        model.setSelectedItem(options.stream().filter(option -> Objects.equals(option.id(), current))
                .findFirst().orElse(null));
        box.setModel(model);
    }

    private static char[] takePassword(JPasswordField field) {
        char[] value = field.getPassword();
        field.setText("");
        return value;
    }

    private static void addField(JPanel fields, String text, JComponent input) {
        JLabel label = new JLabel(text);
        label.setLabelFor(input);
        fields.add(label);
        fields.add(input);
    }

    private record Results(List<User> users, Profiles profiles) {
    }

    private record Profiles(List<Profile> teachers, List<Profile> students) {
        List<Profile> forRole(UserRole role) {
            return switch (role) {
                case ADMIN -> List.of();
                case TEACHER -> teachers;
                case STUDENT -> students;
            };
        }

        String label(User user) {
            Long id = linkedId(user);
            return forRole(user.role()).stream().filter(option -> Objects.equals(option.id(), id))
                    .map(Profile::label).findFirst().orElse("—");
        }
    }

    private record Profile(long id, String label) {
        @Override
        public String toString() {
            return label;
        }
    }
}
