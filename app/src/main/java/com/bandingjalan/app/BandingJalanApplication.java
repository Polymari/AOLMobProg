package com.bandingjalan.app;

import android.app.Application;

import androidx.annotation.NonNull;

import com.bandingjalan.app.data.api.Apis;

public class BandingJalanApplication extends Application {
    private AppContainer container;

    @Override
    public void onCreate() {
        super.onCreate();
        Apis.initCacheDir(this);
        container = new AppContainer(this);
    }

    @NonNull
    public AppContainer getContainer() {
        return container;
    }
}
