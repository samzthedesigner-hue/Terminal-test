package com.aegis.gapterm;

import android.app.Application;
import android.content.Intent;

import java.io.PrintWriter;
import java.io.StringWriter;

public class CrashApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        final Thread.UncaughtExceptionHandler old = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try {
                StringWriter sw = new StringWriter();
                e.printStackTrace(new PrintWriter(sw));
                String trace = sw.toString();
                if (trace.length() > 20000) trace = trace.substring(0, 20000);
                Intent i = new Intent(this, CrashActivity.class);
                i.putExtra("trace", trace);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(i);
                Thread.sleep(1500);
            } catch (Throwable ignored) { }
            if (old != null) old.uncaughtException(t, e);
            else System.exit(1);
        });
    }
}
