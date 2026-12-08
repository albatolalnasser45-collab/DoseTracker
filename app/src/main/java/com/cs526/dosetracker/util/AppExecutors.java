package com.cs526.dosetracker.util;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** One background thread for database work started from broadcast receivers and services. */
public final class AppExecutors {

    private static final ExecutorService DB = Executors.newSingleThreadExecutor();

    private AppExecutors() {
    }

    public static ExecutorService db() {
        return DB;
    }
}
