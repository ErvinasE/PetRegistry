package com.example.petregistry.android;

import android.app.Application;

import com.example.petregistry.android.net.Backend;

/** Runs once when the app process starts: creates the Backend that all screens use. */
public class App extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        Backend.init(this);
    }
}
