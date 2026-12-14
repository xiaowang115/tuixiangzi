package com.woodbox.tuixiangzi;

import android.app.Activity;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

/** Kept in its own class so older Android releases never need to resolve API 33 types. */
final class BackApi33 {
    private BackApi33() {
    }

    static void register(Activity activity, final Runnable action) {
        activity.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                new OnBackInvokedCallback() {
                    @Override
                    public void onBackInvoked() {
                        action.run();
                    }
                });
    }
}
