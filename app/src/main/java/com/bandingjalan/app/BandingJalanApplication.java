package com.bandingjalan.app;

import android.app.Application;

import androidx.annotation.NonNull;

public class BandingJalanApplication extends Application {
    private AppContainer container;

    @Override
    public void onCreate() {
        super.onCreate();
        container = new AppContainer(this);
    }

    @NonNull
    public AppContainer getContainer() {
        return container;
    }
}
