package com.bandingjalan.app;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Shared thread pools for disk/DB, network IO, and main-thread callbacks. */
public final class AppExecutors {
    private final ExecutorService diskIo;
    private final ExecutorService networkIo;
    private final Executor mainThread;

    public AppExecutors() {
        this(
                Executors.newSingleThreadExecutor(),
                Executors.newFixedThreadPool(4),
                new MainThreadExecutor()
        );
    }

    public AppExecutors(
            @NonNull ExecutorService diskIo,
            @NonNull ExecutorService networkIo,
            @NonNull Executor mainThread
    ) {
        this.diskIo = diskIo;
        this.networkIo = networkIo;
        this.mainThread = mainThread;
    }

    @NonNull
    public ExecutorService diskIo() {
        return diskIo;
    }

    @NonNull
    public ExecutorService networkIo() {
        return networkIo;
    }

    @NonNull
    public Executor mainThread() {
        return mainThread;
    }

    /** Direct synchronous executor bundle useful for JUnit unit tests. */
    @NonNull
    public static AppExecutors directForTests() {
        ExecutorService direct = new DirectExecutorService();
        return new AppExecutors(direct, direct, Runnable::run);
    }

    private static final class MainThreadExecutor implements Executor {
        private final Handler mainHandler = new Handler(Looper.getMainLooper());

        @Override
        public void execute(@NonNull Runnable command) {
            mainHandler.post(command);
        }
    }

    private static final class DirectExecutorService extends java.util.concurrent.AbstractExecutorService {
        private volatile boolean shutdown = false;

        @Override
        public void shutdown() {
            shutdown = true;
        }

        @NonNull
        @Override
        public java.util.List<Runnable> shutdownNow() {
            shutdown = true;
            return java.util.Collections.emptyList();
        }

        @Override
        public boolean isShutdown() {
            return shutdown;
        }

        @Override
        public boolean isTerminated() {
            return shutdown;
        }

        @Override
        public boolean awaitTermination(long timeout, @NonNull java.util.concurrent.TimeUnit unit) {
            return true;
        }

        @Override
        public void execute(@NonNull Runnable command) {
            command.run();
        }
    }
}
