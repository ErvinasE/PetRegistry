package com.example.petregistry.android;

import static androidx.test.espresso.matcher.ViewMatchers.withId;

import androidx.test.core.app.ActivityScenario;

import com.example.petregistry.android.net.Backend;

import org.junit.After;
import org.junit.Before;

/**
 * Every UI test starts from the login screen of a clean session, pointed at the TEST api (port 8081).
 * Each test prepares its own data through Rest, so the tests do not depend on each other.
 */
public abstract class BaseTest {

    protected ActivityScenario<MainActivity> scenario;

    @Before
    public void baseSetUp() {
        Backend backend = Backend.get();
        backend.setBaseUrl(Rest.BASE);
        backend.logout();
    }

    @After
    public void baseTearDown() {
        if (scenario != null) {
            scenario.close();
        }
    }

    protected void launch() {
        scenario = ActivityScenario.launch(MainActivity.class);
    }

    /** Starts the app and logs in through the login screen. Waits until the tabs are there. */
    protected void loginAs(String username, String password) {
        launch();
        Ui.type(R.id.username, username);
        Ui.type(R.id.password, password);
        Ui.clickId(R.id.loginButton);
        Ui.waitFor(withId(R.id.bottomNav));
    }

    protected void loginAs(String username) {
        loginAs(username, Rest.PASSWORD);
    }
}
