package com.bandingjalan.app.ui;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

/** Tiny manual ViewModel factory for dependency injection from AppContainer. */
public final class SimpleViewModelFactory<T extends ViewModel> implements ViewModelProvider.Factory {
    public interface Creator<T> {
        @NonNull
        T create();
    }

    private final Creator<T> creator;

    public SimpleViewModelFactory(@NonNull Creator<T> creator) {
        this.creator = creator;
    }

    @NonNull
    @Override
    @SuppressWarnings("unchecked")
    public <M extends ViewModel> M create(@NonNull Class<M> modelClass) {
        return (M) creator.create();
    }
}
