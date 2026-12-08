package com.example.petregistry.android;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isPlatformPopup;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;

import android.view.View;
import android.widget.RatingBar;

import androidx.recyclerview.widget.RecyclerView;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.espresso.NoMatchingViewException;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.ViewInteraction;
import androidx.test.espresso.matcher.BoundedMatcher;
import androidx.test.uiautomator.UiDevice;

import org.hamcrest.Description;
import org.hamcrest.Matcher;

import java.io.File;

/**
 * Small helpers that make Espresso tests readable and stable.
 * The app answers from the network, so a view may appear a moment after the click: waitFor(...) tries again
 * every 200 ms until the view is there (or fails after the timeout with the last error).
 */
public final class Ui {

    public static final long TIMEOUT = 12000;

    private Ui() {
    }

    public static String str(int res) {
        return InstrumentationRegistry.getInstrumentation().getTargetContext().getString(res);
    }

    public static String str(int res, Object... args) {
        return InstrumentationRegistry.getInstrumentation().getTargetContext().getString(res, args);
    }

    /** Waits until a view matching the matcher is displayed. */
    public static void waitFor(Matcher<View> matcher) {
        waitFor(matcher, TIMEOUT);
    }

    public static void waitFor(Matcher<View> matcher, long timeoutMs) {
        long end = System.currentTimeMillis() + timeoutMs;
        Throwable last = null;
        while (System.currentTimeMillis() < end) {
            try {
                onView(matcher).check(matches(isDisplayed()));
                return;
            } catch (Throwable t) {
                last = t;
                sleep(200);
            }
        }
        screenshot("FAIL_waitFor");
        throw new AssertionError("View not displayed in " + timeoutMs + " ms: " + matcher, last);
    }

    /** Waits until no view matching the matcher is displayed any more. */
    public static void waitGone(Matcher<View> matcher) {
        long end = System.currentTimeMillis() + TIMEOUT;
        while (System.currentTimeMillis() < end) {
            try {
                onView(matcher).check(matches(not(isDisplayed())));
                return;
            } catch (NoMatchingViewException e) {
                return;
            } catch (Throwable t) {
                sleep(200);
            }
        }
        screenshot("FAIL_waitGone");
        throw new AssertionError("View is still displayed: " + matcher);
    }

    public static ViewInteraction view(Matcher<View> matcher) {
        waitFor(matcher);
        return onView(matcher);
    }

    public static void tap(Matcher<View> matcher) {
        android.util.Log.d("TESTSTEP", "tap " + matcher);
        waitFor(matcher);
        waitNoSnackbar();
        onView(matcher).perform(click());
    }

    public static void clickId(int id) {
        tap(withId(id));
    }

    /** Scrolls to the view inside a ScrollView, then clicks. */
    public static void scrollClick(Matcher<View> matcher) {
        android.util.Log.d("TESTSTEP", "scrollClick " + matcher);
        Matcher<View> visible = allOf(matcher, androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility(
                androidx.test.espresso.matcher.ViewMatchers.Visibility.VISIBLE));
        waitExists(visible);
        waitNoSnackbar();
        onView(visible).perform(scrollTo(), click());
    }

    /** A snackbar (the short message at the bottom) may cover the button we want to click: wait until it is gone. */
    public static void waitNoSnackbar() {
        waitGone(withId(com.google.android.material.R.id.snackbar_text));
    }

    /** Waits until the view exists. Inside a ScrollView it may be below the screen: it exists but is not "displayed". */
    public static void waitExists(Matcher<View> matcher) {
        long end = System.currentTimeMillis() + TIMEOUT;
        Throwable last = null;
        while (System.currentTimeMillis() < end) {
            try {
                onView(matcher).check(matches(org.hamcrest.Matchers.anything()));
                return;
            } catch (Throwable t) {
                last = t;
                sleep(200);
            }
        }
        screenshot("FAIL_waitExists");
        throw new AssertionError("View does not exist: " + matcher, last);
    }

    /** Matches only the first view (in the view tree) that the inner matcher accepts: for text shown twice. */
    public static Matcher<View> first(Matcher<View> inner) {
        return new org.hamcrest.TypeSafeMatcher<View>() {
            private boolean done;

            @Override
            protected boolean matchesSafely(View view) {
                if (!done && inner.matches(view)) {
                    done = true;
                    return true;
                }
                return false;
            }

            @Override
            public void describeTo(Description description) {
                description.appendText("first ");
                inner.describeTo(description);
            }
        };
    }

    /** Like seeTextAnywhere, with "contains" semantics when contains = true. */
    public static void seeTextAnywhere(String text, boolean contains) {
        waitFor(first(allOf(contains ? withText(containsString(text)) : withText(text), isDisplayed())));
    }

    /** Like seeText, but fine when the same text is shown more than once. */
    public static void seeTextAnywhere(String text) {
        waitFor(first(allOf(withText(text), isDisplayed())));
    }

    public static void clickText(String text) {
        tap(allOf(withText(text), isDisplayed()));
    }

    public static void clickStr(int res) {
        clickText(str(res));
    }

    public static void type(int id, String text) {
        android.util.Log.d("TESTSTEP", "type " + id + " " + text);
        waitExists(withId(id));
        onView(withId(id)).perform(scrollToIfInScroll(), replaceText(text));
    }

    public static void typeScroll(int id, String text) {
        onView(withId(id)).perform(scrollTo(), replaceText(text));
    }

    public static void seeText(String text) {
        waitFor(allOf(withText(text), isDisplayed()));
    }

    public static void seeStr(int res) {
        seeText(str(res));
    }

    public static void seeContains(String part) {
        waitFor(first(allOf(withText(containsString(part)), isDisplayed())));
    }

    public static void notSeeText(String text) {
        waitGone(withText(text));
    }

    /** An exposed dropdown: open it, then choose the line with this text (it is in a popup window). */
    public static void choose(int dropdownId, String itemText) {
        android.util.Log.d("TESTSTEP", "choose " + itemText);
        waitExists(withId(dropdownId));
        for (int attempt = 1; attempt <= 3; attempt++) {
            onView(withId(dropdownId)).perform(scrollToIfInScroll(), openDropDown());
            if (waitInPopup(itemText, 4000)) {
                onView(withText(itemText)).inRoot(isPlatformPopup()).perform(click());
                sleep(700);     // let the popup close and the list reload before the next tap
                return;
            }
            // the popup did not open (or closed again): the next click toggles it
        }
        screenshot("FAIL_popup");
        throw new AssertionError("Dropdown item not shown: " + itemText);
    }

    /** Opens the popup of a drop-down directly (a real touch can be swallowed while the list below is still loading). */
    private static ViewAction openDropDown() {
        return new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return isAssignableFrom(android.widget.AutoCompleteTextView.class);
            }

            @Override
            public String getDescription() {
                return "open the drop-down list";
            }

            @Override
            public void perform(UiController uiController, View view) {
                android.widget.AutoCompleteTextView v = (android.widget.AutoCompleteTextView) view;
                v.requestFocus();
                if (!v.isPopupShowing()) {
                    v.showDropDown();
                }
            }
        };
    }

    private static boolean waitInPopup(String itemText, long timeoutMs) {
        long end = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < end) {
            try {
                onView(withText(itemText)).inRoot(isPlatformPopup()).check(matches(isDisplayed()));
                return true;
            } catch (Throwable t) {
                sleep(200);
            }
        }
        return false;
    }

    /**
     * Looks through ALL rows of the main list (RecyclerView with id "list"): scrolls to each position and asks
     * the row matcher. Returns true when a row matched (and clicks it when click = true).
     * RecyclerViewActions.scrollTo cannot be used: it fails when two rows match, and our lists often have equal titles.
     */
    private static boolean searchList(Matcher<View> rowMatcher, boolean click) {
        boolean[] found = {false};
        onView(withId(R.id.list)).perform(new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return isAssignableFrom(RecyclerView.class);
            }

            @Override
            public String getDescription() {
                return "look through all rows of the list";
            }

            @Override
            public void perform(UiController uiController, View view) {
                RecyclerView rv = (RecyclerView) view;
                if (rv.getAdapter() == null) {
                    return;
                }
                int n = rv.getAdapter().getItemCount();
                for (int i = 0; i < n && !found[0]; i++) {
                    rv.scrollToPosition(i);
                    uiController.loopMainThreadUntilIdle();
                    RecyclerView.ViewHolder holder = rv.findViewHolderForAdapterPosition(i);
                    if (holder != null && rowMatcher.matches(holder.itemView)) {
                        found[0] = true;
                        if (click) {
                            holder.itemView.performClick();
                        }
                    }
                }
            }
        });
        return found[0];
    }

    private static Matcher<View> rowWithText(String text, boolean contains) {
        return androidx.test.espresso.matcher.ViewMatchers.hasDescendant(
                contains ? withText(containsString(text)) : withText(text));
    }

    /** Waits until a row with exactly this text exists in the main list. */
    public static void seeInList(String text) {
        waitFor(withId(R.id.list));
        waitRow(text, false, false);
    }

    /** Clicks the first row that has exactly this text. */
    public static void clickInList(String text) {
        waitFor(withId(R.id.list));
        waitRow(text, false, true);
    }

    /** Clicks the first row that has a text containing "part". */
    public static void openRow(String part) {
        waitFor(withId(R.id.list));
        waitRow(part, true, true);
    }

    private static void waitRow(String text, boolean contains, boolean click) {
        long end = System.currentTimeMillis() + TIMEOUT;
        Throwable last = null;
        while (System.currentTimeMillis() < end) {
            try {
                if (searchList(rowWithText(text, contains), click)) {
                    return;
                }
            } catch (Throwable t) {
                last = t;
            }
            sleep(250);
        }
        screenshot("FAIL_row");
        throw new AssertionError("Row not in the list: " + text, last);
    }

    /**
     * Finds the row of the reservation with this id (the list must show reservations), scrolls to it and clicks it when
     * click = true. Returns -1 when there is no such row, 1 when the row shows an unread number, else 0.
     */
    private static int reservationRow(int reservationId, boolean click) {
        int[] result = {-1};
        onView(withId(R.id.list)).perform(new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return isAssignableFrom(RecyclerView.class);
            }

            @Override
            public String getDescription() {
                return "find the row of reservation " + reservationId;
            }

            @Override
            public void perform(UiController uiController, View view) {
                RecyclerView rv = (RecyclerView) view;
                if (!(rv.getAdapter() instanceof com.example.petregistry.android.ui.RowAdapter)) {
                    return;
                }
                com.example.petregistry.android.ui.RowAdapter adapter = (com.example.petregistry.android.ui.RowAdapter) rv.getAdapter();
                for (int i = 0; i < adapter.getItemCount(); i++) {
                    Object tag = adapter.tagAt(i);
                    if (tag instanceof com.example.petregistry.android.model.Dto.Reservation
                            && ((com.example.petregistry.android.model.Dto.Reservation) tag).id == reservationId) {
                        rv.scrollToPosition(i);
                        uiController.loopMainThreadUntilIdle();
                        RecyclerView.ViewHolder h = rv.findViewHolderForAdapterPosition(i);
                        if (h != null) {
                            View unread = h.itemView.findViewById(R.id.unread);
                            result[0] = unread != null && unread.getVisibility() == View.VISIBLE ? 1 : 0;
                            if (click) {
                                h.itemView.performClick();
                            }
                        }
                        return;
                    }
                }
            }
        });
        return result[0];
    }

    /** Opens the reservation (by its id) from the reservation list. */
    public static void openReservation(int reservationId) {
        waitFor(withId(R.id.list));
        long end = System.currentTimeMillis() + TIMEOUT;
        while (System.currentTimeMillis() < end) {
            try {
                if (reservationRow(reservationId, true) >= 0) {
                    return;
                }
            } catch (Throwable ignored) {
                // the list is being reloaded: try again
            }
            sleep(250);
        }
        screenshot("FAIL_openReservation");
        throw new AssertionError("Reservation not in the list: " + reservationId);
    }

    /** Waits until the row of this reservation shows an unread number. */
    public static void seeUnreadOnReservation(int reservationId) {
        waitFor(withId(R.id.list));
        long end = System.currentTimeMillis() + TIMEOUT;
        while (System.currentTimeMillis() < end) {
            try {
                if (reservationRow(reservationId, false) == 1) {
                    return;
                }
            } catch (Throwable ignored) {
                // try again
            }
            sleep(250);
        }
        screenshot("FAIL_unread");
        throw new AssertionError("No unread number on the row of reservation " + reservationId);
    }

    /** Waits until no row of the main list has exactly this text (the new result may arrive a moment later). */
    public static void notInList(String text) {
        long end = System.currentTimeMillis() + TIMEOUT;
        while (System.currentTimeMillis() < end) {
            try {
                if (!searchList(rowWithText(text, false), false)) {
                    return;
                }
            } catch (Throwable t) {
                return;
            }
            sleep(250);
        }
        screenshot("FAIL_notInList");
        throw new AssertionError("Row is still in the list: " + text);
    }

    /** Waits until the TextInputLayout shows an error message. */
    public static void seeFieldError(int layoutId) {
        waitExists(withId(layoutId));
        long end = System.currentTimeMillis() + TIMEOUT;
        while (System.currentTimeMillis() < end) {
            try {
                onView(withId(layoutId)).check(matches(new BoundedMatcher<View, com.google.android.material.textfield.TextInputLayout>(
                        com.google.android.material.textfield.TextInputLayout.class) {
                    @Override
                    public void describeTo(Description d) {
                        d.appendText("a TextInputLayout with an error message");
                    }

                    @Override
                    protected boolean matchesSafely(com.google.android.material.textfield.TextInputLayout v) {
                        return v.getError() != null && v.getError().length() > 0;
                    }
                }));
                return;
            } catch (Throwable t) {
                sleep(200);
            }
        }
        screenshot("FAIL_fieldError");
        throw new AssertionError("No error message on the field " + layoutId);
    }

    /** Tab of the bottom navigation. */
    public static void tab(int menuId) {
        tap(withId(menuId));
    }

    public static ViewAction scrollToIfInScroll() {
        return new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return org.hamcrest.Matchers.any(View.class);
            }

            @Override
            public String getDescription() {
                return "scroll to the view if it is inside a ScrollView";
            }

            @Override
            public void perform(UiController uiController, View view) {
                android.view.ViewParent p = view.getParent();
                while (p != null) {
                    if (p instanceof android.widget.ScrollView || p instanceof androidx.core.widget.NestedScrollView) {
                        scrollTo().perform(uiController, view);
                        return;
                    }
                    p = p.getParent();
                }
            }
        };
    }

    public static ViewAction setRating(float stars) {
        return new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return org.hamcrest.Matchers.instanceOf(RatingBar.class);
            }

            @Override
            public String getDescription() {
                return "set the rating to " + stars;
            }

            @Override
            public void perform(UiController uiController, View view) {
                ((RatingBar) view).setRating(stars);
            }
        };
    }

    /** Matches the item at a position of a RecyclerView. */
    public static Matcher<View> atPosition(int position, Matcher<View> itemMatcher) {
        return new BoundedMatcher<View, RecyclerView>(RecyclerView.class) {
            @Override
            public void describeTo(Description description) {
                description.appendText("item at position " + position + ": ");
                itemMatcher.describeTo(description);
            }

            @Override
            protected boolean matchesSafely(RecyclerView view) {
                RecyclerView.ViewHolder holder = view.findViewHolderForAdapterPosition(position);
                return holder != null && itemMatcher.matches(holder.itemView);
            }
        };
    }

    public static Matcher<View> contentDescription(String text) {
        return withContentDescription(text);
    }

    public static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Saves a screenshot to the app files folder: adb exec-out run-as <app> cat files/shots/<name>.png > <name>.png */
    public static void screenshot(String name) {
        try {
            File dir = new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getFilesDir(), "shots");
            if (dir.exists() || dir.mkdirs()) {
                boolean ok = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
                        .takeScreenshot(new File(dir, name + ".png"));
                android.util.Log.d("TESTSTEP", "screenshot " + name + " ok=" + ok);
            }
        } catch (RuntimeException e) {
            android.util.Log.d("TESTSTEP", "screenshot failed " + e);
        }
    }
}
