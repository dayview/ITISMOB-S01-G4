package com.purrfolio.mco1;

import android.app.Activity;
import android.view.View;

/**
 * A PetScreenHost that records what it was asked to do, for screens built standalone
 * in instrumented tests (the same role CareCircleAccessibilityTest's StubHost plays there).
 */
final class NoopPetScreenHost implements PetScreenHost {
    private final Activity activity;

    String lastDestination;
    String lastDialedNumber;
    Pet lastSavedPet;
    Boolean lastSaveWasAdding;
    int lastSelectedIndex = -1;
    Pet lastAddedDemoPet;
    boolean exitFormCalled;
    Runnable backHandler;

    NoopPetScreenHost(Activity activity) { this.activity = activity; }

    @Override public void go(String destination) { lastDestination = destination; }
    @Override public void back() { }
    @Override public void choosePhoto() { }
    @Override public void savePet(Pet pet, boolean adding) { lastSavedPet = pet; lastSaveWasAdding = adding; }
    @Override public void selectPet(int index) { lastSelectedIndex = index; }
    @Override public void addDemoPet(Pet pet) { lastAddedDemoPet = pet; }
    @Override public void openSharedPet(SharedPet pet) { }
    @Override public void exitForm() { exitFormCalled = true; }
    @Override public void setBackHandler(Runnable handler) { backHandler = handler; }
    @Override public void dial(String phone) { lastDialedNumber = phone; }
    @Override public void shareText(String title, String body) { }
    @Override public View dock(String screen) { return new View(activity); }
}
