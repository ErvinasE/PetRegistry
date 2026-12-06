package com.example.petregistry.android;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.petregistry.android.model.Dto;
import com.example.petregistry.android.net.Backend;

import org.junit.Test;
import org.junit.runner.RunWith;

/** Login, roles (requirements 2, 3, 4), registration, logout, expired login, no network. */
@RunWith(AndroidJUnit4.class)
public class AuthTest extends BaseTest {

    @Test
    public void wrongPasswordShowsTheServerMessage() {
        launch();
        Ui.type(R.id.username, "anna");
        Ui.type(R.id.password, "wrong-password");
        Ui.clickId(R.id.loginButton);
        Ui.seeText("Neteisingas prisijungimo vardas arba slaptažodis");
        Ui.waitFor(withId(R.id.loginButton));       // still on the login screen
        onView(withId(R.id.bottomNav)).check(matchesNotDisplayed());
    }

    @Test
    public void emptyFieldsAreCheckedBeforeSending() {
        launch();
        Ui.clickId(R.id.loginButton);
        Ui.seeTextAnywhere(Ui.str(R.string.login_required));   // shown under both fields
    }

    @Test
    public void administratorIsRefusedWithDesktopMessage() {
        launch();
        Ui.type(R.id.username, "admin");
        Ui.type(R.id.password, "admin123");
        Ui.clickId(R.id.loginButton);
        Ui.seeStr(R.string.error_use_desktop);
        // nothing was saved: no token
        org.junit.Assert.assertFalse(Backend.get().session().isLoggedIn());
    }

    @Test
    public void companyManagerIsRefusedToo() {
        launch();
        Ui.type(R.id.username, "rasa");
        Ui.type(R.id.password, Rest.PASSWORD);
        Ui.clickId(R.id.loginButton);
        Ui.seeStr(R.string.error_use_desktop);
        org.junit.Assert.assertFalse(Backend.get().session().isLoggedIn());
    }

    @Test
    public void ownerSeesOwnerTabs() {
        loginAs("anna");
        Ui.waitFor(withId(R.id.nav_services));
        Ui.waitFor(withId(R.id.nav_reservations));
        Ui.waitFor(withId(R.id.nav_pets));
        Ui.waitFor(withId(R.id.nav_profile));
        onView(withId(R.id.nav_calendar)).check(doesNotExist());
        Ui.screenshot("auth_owner_tabs");
        org.junit.Assert.assertEquals(Dto.Role.PET_OWNER, Backend.get().session().role());
    }

    @Test
    public void caretakerSeesCaretakerTabs() {
        loginAs("tomas");
        Ui.waitFor(withId(R.id.nav_reservations));
        Ui.waitFor(withId(R.id.nav_calendar));
        Ui.waitFor(withId(R.id.nav_profile));
        onView(withId(R.id.nav_services)).check(doesNotExist());
        onView(withId(R.id.nav_pets)).check(doesNotExist());
        org.junit.Assert.assertEquals(Dto.Role.CARETAKER, Backend.get().session().role());
    }

    @Test
    public void independentCaretakerCanLogIn() {
        loginAs("lukas");
        Ui.waitFor(withId(R.id.nav_calendar));
    }

    @Test
    public void loginSurvivesRestartOfTheScreen() {
        loginAs("anna");
        scenario.recreate();                        // like turning the phone
        Ui.waitFor(withId(R.id.nav_pets));
    }

    @Test
    public void logoutGoesBackToLogin() {
        loginAs("anna");
        Ui.tab(R.id.nav_profile);
        Ui.scrollClick(withId(R.id.logoutButton));
        Ui.waitFor(withId(R.id.loginButton));
        org.junit.Assert.assertFalse(Backend.get().session().isLoggedIn());
    }

    @Test
    public void registerNewOwnerThenLogin() throws Exception {
        String username = "test" + (System.currentTimeMillis() % 1000000);
        launch();
        Ui.clickId(R.id.registerButton);
        Ui.type(R.id.username, username);
        Ui.type(R.id.password, "Slaptazodis1");
        Ui.type(R.id.firstName, "Testas");
        Ui.type(R.id.lastName, "Testauskas");
        Ui.type(R.id.email, username + "@example.com");
        Ui.type(R.id.phone, "+37061234567");
        Ui.type(R.id.address, "Vilnius");
        Ui.scrollClick(withId(R.id.registerButton));
        Ui.seeStr(R.string.register_done);
        Ui.waitFor(withId(R.id.loginButton));       // back on the login screen
        Ui.type(R.id.username, username);
        Ui.type(R.id.password, "Slaptazodis1");
        Ui.clickId(R.id.loginButton);
        Ui.waitFor(withId(R.id.nav_services));
        Ui.tab(R.id.nav_pets);
        Ui.seeStr(R.string.pets_empty);             // a new owner has no pets
    }

    @Test
    public void registrationShowsServerMessagesUnderTheFields() {
        launch();
        Ui.clickId(R.id.registerButton);
        Ui.type(R.id.username, "x");
        Ui.type(R.id.email, "not-an-email");
        Ui.type(R.id.phone, "123");
        Ui.scrollClick(withId(R.id.registerButton));
        Ui.seeText("Prisijungimo vardas: 3–30 simbolių, tik raidės, skaitmenys ir _");
        Ui.seeText("Neteisingas el. pašto formatas");
        Ui.seeText("Telefonas turi būti +370 ir 8 skaitmenys");
        Ui.seeText("Įveskite vardą");
        Ui.screenshot("auth_register_errors");
    }

    @Test
    public void expiredLoginGoesToTheLoginScreen() {
        // a saved login with a token the server does not know -> the first call gets 401
        Dto.LoginResponse fake = new Dto.LoginResponse();
        fake.id = 7;
        fake.role = Dto.Role.PET_OWNER;
        fake.fullName = "Anna";
        fake.token = "this-token-is-not-valid";
        Backend.get().session().save(fake);
        launch();
        Ui.waitFor(withId(R.id.loginButton));
        Ui.seeStr(R.string.error_session_expired);
        org.junit.Assert.assertFalse(Backend.get().session().isLoggedIn());
    }

    @Test
    public void noNetworkShowsAMessage() {
        Backend.get().setBaseUrl("http://localhost:9/");        // nobody listens here
        launch();
        Ui.type(R.id.username, "anna");
        Ui.type(R.id.password, Rest.PASSWORD);
        Ui.clickId(R.id.loginButton);
        Ui.seeStr(R.string.error_network);
        Backend.get().setBaseUrl(Rest.BASE);
    }

    @Test
    public void serverAddressCanBeChanged() {
        launch();
        Ui.clickId(R.id.serverButton);
        Ui.seeStr(R.string.login_server_title);
        Ui.clickStr(R.string.cancel);
        onView(allOf(withText(R.string.login_server_title), isDisplayed())).check(doesNotExist());
    }

    private static androidx.test.espresso.ViewAssertion matchesNotDisplayed() {
        return androidx.test.espresso.assertion.ViewAssertions.matches(
                org.hamcrest.Matchers.not(isDisplayed()));
    }
}
