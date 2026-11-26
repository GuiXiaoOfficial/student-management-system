package edu.nuist.sms.service;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;

final class ServiceSupport {
    static final int DUPLICATE_KEY = 1062;
    static final int REFERENCED_ROW = 1451;
    static final int MISSING_PARENT = 1452;

    private ServiceSupport() {
    }

    static String trim(String value) {
        return value == null ? "" : value.strip();
    }

    static String requiredText(String value, String label, int limit) throws ServiceException {
        String text = trim(value);
        if (text.isEmpty()) {
            throw new ServiceException(label + "不能为空。");
        }
        if (text.codePointCount(0, text.length()) > limit) {
            throw new ServiceException(label + "不能超过 " + limit + " 个字符。");
        }
        return text;
    }

    static void requireSelection(long id, String label) throws ServiceException {
        if (id <= 0) {
            throw new ServiceException("请选择有效的" + label + "。");
        }
    }

    static void requireExisting(boolean exists, String label) throws ServiceException {
        if (!exists) {
            throw new ServiceException("该" + label + "已不存在，请刷新列表。");
        }
    }

    static <T> T query(DatabaseWork<T> work) throws ServiceException {
        return access(work, Map.of());
    }

    static <T> T access(DatabaseWork<T> work, Map<Integer, String> constraintMessages)
            throws ServiceException {
        try {
            return work.execute();
        } catch (IOException exception) {
            throw new ServiceException("无法读取本地数据库配置，请检查 db.properties。", exception);
        } catch (SQLException exception) {
            String message = constraintMessages.get(exception.getErrorCode());
            if (message != null) {
                throw new ServiceException(message, exception);
            }
            String state = exception.getSQLState();
            int code = exception.getErrorCode();
            if ((state != null && (state.startsWith("08") || state.equals("28000")))
                    || code == 1044 || code == 1045 || code == 1049) {
                throw new ServiceException("无法连接数据库，请检查 MySQL 服务和本地数据库配置。", exception);
            }
            throw new ServiceException("数据库操作失败，请检查账号权限和表结构后重试。", exception);
        }
    }

    @FunctionalInterface
    interface DatabaseWork<T> {
        T execute() throws IOException, SQLException, ServiceException;
    }
}
