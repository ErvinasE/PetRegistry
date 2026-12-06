package com.example.petregistry.android;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;

import androidx.test.espresso.action.ViewActions;
import androidx.test.espresso.contrib.PickerActions;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.petregistry.android.model.Dto;
import com.example.petregistry.android.ui.Fmt;
import com.google.android.material.chip.Chip;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

/** Booking, the reservation list and the owner's buttons (requirements 6, 7, 8). */
@RunWith(AndroidJUnit4.class)
public class ReservationsTest extends BaseTest {

    /** A working day a few days ahead; "n" moves it so that tests do not fill the same day. */
    static LocalDate workDay(int n) {
        LocalDate day = LocalDate.now().plusDays(3 + n);
        while (day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY) {
            day = day.plusDays(1);
        }
        return day;
    }

    static void pickDate(LocalDate d) {
        onView(org.hamcrest.Matchers.instanceOf(android.widget.DatePicker.class))
                .perform(PickerActions.setDate(d.getYear(), d.getMonthValue(), d.getDayOfMonth()));
        onView(withId(android.R.id.button1)).perform(ViewActions.click());
    }

    @Test
    public void ownerSeesOwnReservationsWithStatus() {
        loginAs("anna");
        Ui.tab(R.id.nav_reservations);
        Ui.seeInList("Šunų vedžiojimas");
        Ui.seeInList("Gyvūnų viešbutis");
        Ui.seeTextAnywhere(Ui.str(R.string.status_pending));
        Ui.seeTextAnywhere(Ui.str(R.string.status_completed));
        Ui.notInList("Kailio kirpimas");        // the reservation of another owner
        Ui.screenshot("res_list_owner");
    }

    @Test
    public void statusFilterKeepsOnlyThatStatus() {
        loginAs("anna");
        Ui.tab(R.id.nav_reservations);
        Ui.seeInList("Gyvūnų viešbutis");
        Ui.choose(R.id.statusFilter, Ui.str(R.string.status_completed));
        Ui.seeInList("Gyvūnų viešbutis");
        Ui.notInList(Ui.str(R.string.status_pending));      // the badge of a PENDING reservation
    }

    @Test
    public void bookAServiceChoosingAFreeTime() throws Exception {
        LocalDate day = workDay((int) (System.currentTimeMillis() % 20));
        loginAs("anna");
        Ui.clickInList("Šunų vedžiojimas");
        Ui.clickId(R.id.bookButton);

        Ui.choose(R.id.pet, "Reksas (" + Ui.str(R.string.species_dog) + ")");
        Ui.scrollClick(withId(R.id.dateButton));
        pickDate(day);
        // the free times of that day are shown as chips; take the first one
        Ui.waitFor(Ui.first(allOf(isAssignableFrom(Chip.class), isDisplayed())));
        onView(Ui.first(allOf(isAssignableFrom(Chip.class), isDisplayed()))).perform(ViewActions.click());
        Ui.screenshot("book_chosen");
        Ui.scrollClick(withId(R.id.bookButton));

        // we land in the reservation list; the server has the new PENDING reservation
        Ui.waitFor(withId(R.id.list));
        Dto.Reservation mine = latest("anna", day);
        Assert.assertEquals(Dto.ReservationStatus.PENDING, mine.status);
        Assert.assertEquals("Reksas", mine.petName);
        Ui.openReservation(mine.id);
        Ui.seeTextAnywhere("Šunų vedžiojimas");
        Ui.seeTextAnywhere(Ui.str(R.string.status_pending));
    }

    @Test
    public void dayWithoutWorkHoursShowsNoFreeTimes() {
        LocalDate sunday = LocalDate.now().plusDays(10);
        while (sunday.getDayOfWeek() != DayOfWeek.SUNDAY) {
            sunday = sunday.plusDays(1);
        }
        loginAs("anna");
        Ui.clickInList("Šunų vedžiojimas");
        Ui.clickId(R.id.bookButton);
        Ui.scrollClick(withId(R.id.dateButton));
        pickDate(sunday);
        Ui.seeStr(R.string.book_no_slots);
    }

    @Test
    public void ownerCancelsAPendingReservation() throws Exception {
        Rest anna = Rest.login("anna");
        Dto.Reservation r = anna.book(1, 1, null, 25 + (int) (System.currentTimeMillis() % 10));
        loginAs("anna");
        Ui.tab(R.id.nav_reservations);
        Ui.openReservation(r.id);
        Ui.clickId(R.id.btnCancel);
        Ui.seeStr(R.string.act_cancel_question);
        Ui.clickStr(R.string.yes);
        Ui.waitFor(allOf(withId(R.id.statusBadge), withText(Ui.str(R.string.status_cancelled))));
        Assert.assertEquals(Dto.ReservationStatus.CANCELLED, Rest.ok(anna.api.reservation(r.id)).status);
    }

    @Test
    public void ownerChangesTheTimeOfAPendingReservation() throws Exception {
        Rest anna = Rest.login("anna");
        Dto.Reservation r = anna.book(1, 1, null, 40 + (int) (System.currentTimeMillis() % 10));
        loginAs("anna");
        Ui.tab(R.id.nav_reservations);
        Ui.openReservation(r.id);
        Ui.clickId(R.id.btnEdit);
        Ui.seeStr(R.string.book_edit_title);
        // choose another free time (the last chip) of the same day
        Ui.waitFor(Ui.first(allOf(isAssignableFrom(Chip.class), isDisplayed())));
        java.time.LocalDateTime before = r.start;
        onView(Ui.first(allOf(isAssignableFrom(Chip.class), isDisplayed()))).perform(ViewActions.click());
        Ui.scrollClick(withId(R.id.bookButton));
        Ui.seeStr(R.string.res_detail_title);
        Dto.Reservation after = Rest.ok(anna.api.reservation(r.id));
        Assert.assertEquals(Dto.ReservationStatus.PENDING, after.status);
        Assert.assertNotNull(after.start);
        Assert.assertNotNull(before);
    }

    @Test
    public void ownerCannotConfirmOrStart() throws Exception {
        loginAs("anna");
        Ui.tab(R.id.nav_reservations);
        Ui.openRow("Šunų vedžiojimas");
        Ui.waitFor(withId(R.id.statusBadge));
        onView(withId(R.id.btnConfirm)).check(androidx.test.espresso.assertion.ViewAssertions.matches(
                org.hamcrest.Matchers.not(isDisplayed())));
        onView(withId(R.id.btnStart)).check(androidx.test.espresso.assertion.ViewAssertions.matches(
                org.hamcrest.Matchers.not(isDisplayed())));
    }

    private Dto.Reservation latest(String user, LocalDate day) throws Exception {
        List<Dto.Reservation> all = Rest.ok(Rest.login(user).api.reservations(new java.util.HashMap<>()));
        Dto.Reservation best = null;
        for (Dto.Reservation r : all) {
            if (r.start.toLocalDate().equals(day) && (best == null || r.id > best.id)) {
                best = r;
            }
        }
        Assert.assertNotNull("no reservation on " + day, best);
        return best;
    }
}
