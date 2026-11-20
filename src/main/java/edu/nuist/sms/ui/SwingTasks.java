package edu.nuist.sms.ui;

import edu.nuist.sms.service.ServiceException;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.SwingWorker;

final class SwingTasks {
    private SwingTasks() {
    }

    static <T> void submit(Callable<T> work, Consumer<T> success, Consumer<String> failure) {
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return work.call();
            }

            @Override
            protected void done() {
                try {
                    success.accept(get());
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    failure.accept("操作被中断，请重试。");
                } catch (ExecutionException exception) {
                    Throwable cause = exception.getCause();
                    failure.accept(cause instanceof ServiceException serviceException
                            ? serviceException.getMessage() : "操作失败，请重试。");
                }
            }
        }.execute();
    }
}
