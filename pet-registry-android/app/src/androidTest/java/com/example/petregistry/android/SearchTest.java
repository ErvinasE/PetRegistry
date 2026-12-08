package com.example.petregistry.android;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

/** Search, filters and sorting of the services (requirement 6), and the service detail. */
@RunWith(AndroidJUnit4.class)
public class SearchTest extends BaseTest {

    @Test
    public void listShowsAllBookableServices() {
        loginAs("anna");
        Ui.seeInList("Šunų vedžiojimas");
        Ui.seeInList("Kailio kirpimas");
        Ui.seeInList("Veterinaro konsultacija");
        Ui.screenshot("search_list");
    }

    @Test
    public void searchByTitle() {
        loginAs("anna");
        Ui.seeInList("Kailio kirpimas");
        Ui.type(R.id.searchTitle, "vedž");
        Ui.seeInList("Šunų vedžiojimas");
        Ui.notInList("Kailio kirpimas");
        Ui.notInList("Veterinaro konsultacija");
    }

    @Test
    public void emptyResultShowsMessage() {
        loginAs("anna");
        Ui.type(R.id.searchTitle, "nėraTokiosPaslaugos");
        Ui.seeStr(R.string.services_empty);
    }

    @Test
    public void filterByType() {
        loginAs("anna");
        Ui.clickId(R.id.filtersButton);
        Ui.choose(R.id.fType, Ui.str(R.string.type_boarding));
        Ui.clickStr(R.string.filter_apply);
        Ui.seeInList("Gyvūnų viešbutis");
        Ui.notInList("Šunų vedžiojimas");
        Ui.notInList("Kailio kirpimas");
        // the button shows how many filters are on
        Ui.seeText(Ui.str(R.string.search_filters_n, 1));
    }

    @Test
    public void filterByCityAndPrice() {
        loginAs("anna");
        Ui.clickId(R.id.filtersButton);
        Ui.type(R.id.fCity, "Kaunas");
        Ui.type(R.id.fMaxPrice, "35");
        Ui.clickStr(R.string.filter_apply);
        Ui.seeInList("Gyvūnų viešbutis");          // Kaunas, 30 €
        Ui.notInList("Veterinaro konsultacija"); // Kaunas, 40 € is over the limit
        Ui.notInList("Šunų vedžiojimas");        // Vilnius
    }

    @Test
    public void filterBySpeciesCat() {
        loginAs("anna");
        Ui.clickId(R.id.filtersButton);
        Ui.choose(R.id.fSpecies, Ui.str(R.string.species_cat));
        Ui.clickStr(R.string.filter_apply);
        Ui.seeInList("Kailio kirpimas");
        Ui.notInList("Šunų vedžiojimas");        // dogs only
    }

    @Test
    public void clearFiltersShowsEverythingAgain() {
        loginAs("anna");
        Ui.clickId(R.id.filtersButton);
        Ui.choose(R.id.fType, Ui.str(R.string.type_boarding));
        Ui.clickStr(R.string.filter_apply);
        Ui.notInList("Kailio kirpimas");
        Ui.clickId(R.id.filtersButton);
        Ui.clickStr(R.string.filter_clear_all);
        Ui.seeInList("Kailio kirpimas");
        Ui.seeInList("Šunų vedžiojimas");
    }

    @Test
    public void sortByPriceDescendingPutsTheMostExpensiveFirst() {
        loginAs("anna");
        Ui.choose(R.id.sortBy, Ui.str(R.string.sort_price));
        Ui.clickId(R.id.directionButton);             // ↓ descending
        Ui.waitFor(Ui.atPosition(0, hasDescendant(withText("Veterinaro konsultacija"))));   // 40 €
        Ui.clickId(R.id.directionButton);             // ↑ ascending
        Ui.waitFor(Ui.atPosition(0, hasDescendant(withText("Šunų vedžiojimas"))));          // 15 €
    }

    @Test
    public void filtersSurviveRotation() {
        loginAs("anna");
        Ui.clickId(R.id.filtersButton);
        Ui.choose(R.id.fType, Ui.str(R.string.type_boarding));
        Ui.clickStr(R.string.filter_apply);
        Ui.notInList("Kailio kirpimas");
        scenario.recreate();                          // the ViewModel keeps the filter
        Ui.waitFor(withId(R.id.nav_services));
        Ui.seeInList("Gyvūnų viešbutis");
        Ui.notInList("Kailio kirpimas");
    }

    @Test
    public void freeTimeFilterKeepsOnlyServicesWithAFreeTimeThatDay() throws Exception {
        // 2027-03-15 is a Monday: Tomas (Letenėlė) works 09-18, so company 1 services have free times;
        // a Sunday has no work hours, so nothing is free.
        loginAs("anna");
        Ui.clickId(R.id.filtersButton);
        Ui.scrollClick(withId(R.id.fDate));
        pickDate(2027, 3, 14);                      // Sunday
        Ui.clickStr(R.string.filter_apply);
        Ui.seeStr(R.string.services_empty);
    }

    @Test
    public void detailShowsPriceCaretakersAndBookButton() {
        loginAs("anna");
        Ui.clickInList("Šunų vedžiojimas");
        Ui.seeTextAnywhere("Šunų vedžiojimas");
        Ui.seeContains("15.00 €");
        Ui.seeText("Tomas Petraitis");              // a caretaker of Letenėlė
        Ui.waitFor(allOf(withId(R.id.bookButton), isDisplayed()));
        // contact data of the caretaker is NOT shown to an owner (requirement 3)
        onView(withText(containsString("@"))).check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist());
        Ui.screenshot("search_detail");
    }

    @Test
    public void distanceSearchUsesTheDeviceLocation() {
        // the user (or the emulator) already gave a position; allow the permission so there is no system dialog
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getUiAutomation()
                .grantRuntimePermission("com.example.petregistry.android", "android.permission.ACCESS_FINE_LOCATION");
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getUiAutomation()
                .grantRuntimePermission("com.example.petregistry.android", "android.permission.ACCESS_COARSE_LOCATION");
        loginAs("anna");
        Ui.clickId(R.id.filtersButton);
        Ui.scrollClick(withId(R.id.fUseLocation));
        // either the position is found, or the app says it cannot find it (no crash in both cases)
        long end = System.currentTimeMillis() + 15000;
        boolean found = false;
        while (System.currentTimeMillis() < end && !found) {
            try {
                onView(withId(R.id.fLocationInfo)).check(matches(withText(containsString("Vieta nustatyta"))));
                found = true;
            } catch (Throwable t) {
                Ui.sleep(300);
            }
        }
        Ui.screenshot("search_location");
        org.junit.Assert.assertTrue("the device location was not found (set it in the emulator: Extended controls > Location)", found);
        Ui.type(R.id.fMaxDistance, "20000");
        Ui.clickStr(R.string.filter_apply);
        Ui.seeContains(" km");                      // the distance is shown in the result rows
    }

    private static void pickDate(int year, int month, int day) {
        onView(org.hamcrest.Matchers.instanceOf(android.widget.DatePicker.class))
                .perform(androidx.test.espresso.contrib.PickerActions.setDate(year, month, day));
        onView(withId(android.R.id.button1)).perform(androidx.test.espresso.action.ViewActions.click());
    }
}
