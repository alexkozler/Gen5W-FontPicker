package com.fontpicker.app;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** The threads. They end when they have had nothing to do for a while. */
final class Work {
    /** Files and NEMESIS, one after the other: what is asked after a save sees that save. */
    static final ThreadPoolExecutor IO = pool(1);
    /** The internet. */
    static final ThreadPoolExecutor NET = pool(3);
    /** The names in the list. */
    static final ThreadPoolExecutor NAMES = pool(Names.THREADS);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Work() {}

    private static ThreadPoolExecutor pool(int threads) {
        ThreadPoolExecutor p = new ThreadPoolExecutor(threads, threads, 10, TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>());
        p.allowCoreThreadTimeOut(true);
        return p;
    }

    static void main(Runnable r) {
        MAIN.post(r);
    }
}
