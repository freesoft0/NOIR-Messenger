package it.octogram.android.noir.network;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

import it.octogram.android.noir.api.NoirAiBackendApi;
import it.octogram.android.noir.api.NoirAiException;
import it.octogram.android.noir.api.NoirAiModels;
import it.octogram.android.noir.config.NoirConfig;

/**
 * Facade managing background execution, main-thread callbacks, cancellation,
 * and clean switching between StubNoirAiBackendClient and HttpNoirAiBackendClient.
 */
public final class NoirAiService {

    public interface Callback<T> {
        void onSuccess(T result);

        void onError(NoirAiException error);
    }

    public static final class RequestHandle {
        private final AtomicBoolean cancelled = new AtomicBoolean(false);
        private volatile Future<?> future;

        void attach(Future<?> future) {
            this.future = future;
            if (cancelled.get() && future != null) {
                future.cancel(true);
            }
        }

        public void cancel() {
            cancelled.set(true);
            Future<?> f = this.future;
            if (f != null) {
                f.cancel(true);
            }
        }

        public boolean isCancelled() {
            return cancelled.get();
        }
    }

    private static final NoirAiService INSTANCE = new NoirAiService();

    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "NOIR-AI-Worker");
        t.setDaemon(true);
        return t;
    });
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final StubNoirAiBackendClient stubClient = new StubNoirAiBackendClient();
    private final HttpNoirAiBackendClient httpClient = new HttpNoirAiBackendClient();
    private volatile NoirAiBackendApi customClientOverride;

    private NoirAiService() {
    }

    public static NoirAiService getInstance() {
        return INSTANCE;
    }

    /**
     * Allows swapping in a future real NOIR AI Backend adapter without altering UI or Telegram code.
     */
    public void setCustomClientOverride(NoirAiBackendApi override) {
        this.customClientOverride = override;
    }

    public NoirAiBackendApi getActiveClient() {
        NoirAiBackendApi override = this.customClientOverride;
        if (override != null) {
            return override;
        }
        return NoirConfig.isStubModeEnabled() ? stubClient : httpClient;
    }

    public boolean isUsingStubMode() {
        return customClientOverride == null && NoirConfig.isStubModeEnabled();
    }

    public String getStatusBadgeLabel() {
        if (customClientOverride != null) {
            return "CUSTOM";
        }
        if (NoirConfig.isStubModeEnabled()) {
            return "STUB";
        }
        return NoirConfig.getBackendBaseUrl().isEmpty() ? "NO ENDPOINT" : "HTTP";
    }

    public RequestHandle checkHealth(Callback<NoirAiModels.BackendHealthStatus> callback) {
        return runAsync(() -> getActiveClient().checkHealth(), callback);
    }

    public RequestHandle sendMessage(NoirAiModels.AiAgentRequest request, Callback<NoirAiModels.AiAgentResponse> callback) {
        return runAsync(() -> getActiveClient().sendMessage(request), callback);
    }

    public RequestHandle submitActionDecision(NoirAiModels.ActionDecisionRequest request, Callback<NoirAiModels.ActionDecisionResponse> callback) {
        return runAsync(() -> getActiveClient().submitActionDecision(request), callback);
    }

    private interface ThrowingTask<T> {
        T run() throws NoirAiException;
    }

    private <T> RequestHandle runAsync(ThrowingTask<T> task, Callback<T> callback) {
        RequestHandle handle = new RequestHandle();
        Future<?> future = executor.submit(() -> {
            try {
                T result = task.run();
                if (!handle.isCancelled()) {
                    mainHandler.post(() -> {
                        if (!handle.isCancelled() && callback != null) {
                            callback.onSuccess(result);
                        }
                    });
                }
            } catch (NoirAiException e) {
                if (!handle.isCancelled()) {
                    mainHandler.post(() -> {
                        if (!handle.isCancelled() && callback != null) {
                            callback.onError(e);
                        }
                    });
                }
            } catch (Throwable t) {
                NoirAiException wrapped = new NoirAiException(NoirAiException.ErrorCode.NETWORK, "Unexpected NOIR AI error: " + t.getMessage(), t);
                if (!handle.isCancelled()) {
                    mainHandler.post(() -> {
                        if (!handle.isCancelled() && callback != null) {
                            callback.onError(wrapped);
                        }
                    });
                }
            }
        });
        handle.attach(future);
        return handle;
    }
}
