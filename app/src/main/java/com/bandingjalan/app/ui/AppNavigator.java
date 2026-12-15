package com.bandingjalan.app.ui;

import androidx.annotation.Nullable;

/** Navigation contract implemented by MainActivity. */
public interface AppNavigator {
    void openOnboarding();
    void openLogin();
    void openRegister();
    void openMainApp();
    void openTab(int menuItemId);
    void openSetup(@Nullable Long groupId);
    void openCandidateDetail(long groupId, long candidateId);
    void openCompare(long groupId);
    void openItinerary(long groupId);
    void goBack();
}
