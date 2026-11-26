package edu.nuist.sms.ui;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Function;

final class ReadOnlyPanel<T> extends ManagementPanel<T> {
    private final Callable<List<T>> loader;
    private final Function<T, Object[]> toCells;

    ReadOnlyPanel(String title, String[] columns, Callable<List<T>> loader, Function<T, Object[]> toCells) {
        super(title, true, columns);
        this.loader = loader;
        this.toCells = toCells;
    }

    @Override
    void reload(String notice) {
        runQuery("正在查询…", "查询失败。", loader, rows -> showRows(notice, rows, toCells));
    }

    @Override
    void openEditor(T record) {
        throw new UnsupportedOperationException();
    }

    @Override
    void remove(T record) {
        throw new UnsupportedOperationException();
    }
}
