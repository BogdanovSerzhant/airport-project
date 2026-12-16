package airport.client.api;

import airport.client.ClientMain;

import javax.swing.JOptionPane;
import javax.swing.SwingWorker;
import java.awt.Component;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

// Сетевые вызовы Swing: запрос в фоне, результат и ошибки — в потоке интерфейса.
public final class UiAsync {
    private UiAsync() {
    }

    public static <T> void run(Component parent, Callable<T> call, Consumer<T> onOk) {
        run(parent, call, onOk, null, null);
    }

    // onDone выполняется после ответа в любом случае (например, чтобы включить кнопку).
    public static <T> void run(Component parent, Callable<T> call, Consumer<T> onOk, Runnable onDone) {
        run(parent, call, onOk, null, onDone);
    }

    // onError == null: ошибка показывается в JOptionPane; иначе её обрабатывает onError.
    public static <T> void run(Component parent, Callable<T> call, Consumer<T> onOk,
                               Consumer<ApiException> onError, Runnable onDone) {
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return call.call();
            }

            @Override
            protected void done() {
                T result;
                try {
                    result = get();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (ExecutionException e) {
                    handleError(e.getCause());
                    return;
                }
                if (onDone != null) {
                    onDone.run();
                }
                onOk.accept(result);
            }

            private void handleError(Throwable cause) {
                if (onDone != null) {
                    onDone.run();
                }
                ApiException ex = cause instanceof ApiException a ? a
                        : new ApiException(0, "Внутренняя ошибка клиента");
                if (ex.getStatus() == 401 && ApiClient.get().hasToken()) {
                    ClientMain.showLogin("Сеанс завершён, войдите снова");
                } else if (onError != null) {
                    onError.accept(ex);
                } else {
                    JOptionPane.showMessageDialog(parent, ex.getMessage(), "Ошибка", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }
}
