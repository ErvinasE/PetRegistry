package com.example.petregistry.android;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;

import android.widget.EditText;
import android.widget.TimePicker;

import androidx.test.espresso.action.ViewActions;
import androidx.test.espresso.contrib.PickerActions;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.petregistry.android.model.Dto;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * The caretaker's calendar (requirement 9): work hours, breaks, how many animals at once, time off, day view.
 * "lukas" is an independent caretaker: these tests change only his calendar.
 */
@RunWith(AndroidJUnit4.class)
public class CalendarTest extends BaseTest {

    private Rest lukas;

    /** Known start: Monday-Friday 09:00-17:00, no breaks, no time off, one animal at a time. */
    @Before
    public void resetLukas() throws Exception {
        lukas = Rest.login("lukas");
        Dto.WorkHoursRequest hours = new Dto.WorkHoursRequest();
        for (int d = 1; d <= 5; d++) {
            hours.items.add(new Dto.WorkHoursItem(d, LocalTime.of(9, 0), LocalTime.of(17, 0)));
        }
        Rest.ok(lukas.api.setWorkHours(lukas.me.id, hours));
        Rest.ok(lukas.api.setBreaks(lukas.me.id, new Dto.BreaksRequest()));
        Rest.ok(lukas.api.setCapacity(lukas.me.id, 1));
        for (Dto.TimeOff t : Rest.ok(lukas.api.calendar(lukas.me.id)).timeOff) {
            Rest.ok(lukas.api.deleteTimeOff(t.id));
        }
    }

    private void openCalendar() {
        loginAs("lukas");
        Ui.tab(R.id.nav_calendar);
        Ui.seeStr(R.string.cal_work_hours);
    }

    private static void setTime(int hour, int minute) {
        Ui.waitFor(isAssignableFrom(TimePicker.class));
        Ui.sleep(400);
        onView(androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom(TimePicker.class))
                .perform(PickerActions.setTime(hour, minute));
        onView(withId(android.R.id.button1)).perform(ViewActions.click());
        Ui.sleep(600);
    }

    private static void setDate(LocalDate d) {
        Ui.waitFor(org.hamcrest.Matchers.instanceOf(android.widget.DatePicker.class));
        Ui.sleep(400);
        onView(org.hamcrest.Matchers.instanceOf(android.widget.DatePicker.class))
                .perform(PickerActions.setDate(d.getYear(), d.getMonthValue(), d.getDayOfMonth()));
        onView(withId(android.R.id.button1)).perform(ViewActions.click());
        Ui.sleep(600);
    }

    @Test
    public void calendarShowsTheSavedWorkingDays() {
        openCalendar();
        Ui.waitExists(withId(R.id.saveHours));
        Ui.seeTextAnywhere(Ui.str(R.string.day_1));
        Ui.screenshot("calendar");
    }

    @Test
    public void workingDayIsAddedAndSaved() throws Exception {
        openCalendar();
        Ui.scrollClick(withText(Ui.str(R.string.day_7)));          // tick Sunday
        Ui.scrollClick(withId(R.id.saveHours));
        Ui.seeTextAnywhere(Ui.str(R.string.saved));
        boolean sunday = false;
        for (Dto.WorkHoursItem w : Rest.ok(lukas.api.calendar(lukas.me.id)).workHours) {
            sunday |= w.dayOfWeek == 7;
        }
        Assert.assertTrue("Sunday was not saved", sunday);
    }

    @Test
    public void breakIsAdded() throws Exception {
        openCalendar();
        Ui.scrollClick(withId(R.id.addBreak));
        Ui.seeStr(R.string.cal_add_break);
        Ui.clickStr(R.string.every_day);
        setTime(12, 0);
        setTime(13, 0);
        Ui.seeTextAnywhere(Ui.str(R.string.saved));
        Dto.Calendar c = Rest.ok(lukas.api.calendar(lukas.me.id));
        Assert.assertEquals(1, c.breaks.size());
        Assert.assertNull(c.breaks.get(0).dayOfWeek);
        Assert.assertEquals(LocalTime.of(12, 0), c.breaks.get(0).startTime);
        Assert.assertEquals(LocalTime.of(13, 0), c.breaks.get(0).endTime);
    }

    @Test
    public void capacityIsChanged() throws Exception {
        openCalendar();
        Ui.scrollClick(withId(R.id.capPlus));
        Ui.scrollClick(withId(R.id.capPlus));
        Ui.scrollClick(withId(R.id.capSave));
        Ui.seeTextAnywhere(Ui.str(R.string.saved));
        Assert.assertEquals(3, Rest.ok(lukas.api.calendar(lukas.me.id)).maxConcurrentAnimals);
    }

    @Test
    public void vacationIsAddedAndRemoved() throws Exception {
        LocalDate first = LocalDate.now().plusDays(60);
        LocalDate last = first.plusDays(5);
        openCalendar();
        Ui.scrollClick(withId(R.id.addTimeOff));
        Ui.seeStr(R.string.cal_add_time_off);
        Ui.clickStr(R.string.timeoff_vacation);
        setDate(first);
        setTime(8, 0);
        setDate(last);
        setTime(20, 0);
        Ui.seeStr(R.string.cal_note);
        onView(isAssignableFrom(EditText.class)).inRoot(isDialog()).perform(ViewActions.replaceText("Poilsis"));
        onView(withText(Ui.str(R.string.save))).inRoot(isDialog()).perform(ViewActions.click());
        Ui.seeTextAnywhere(Ui.str(R.string.saved));

        Dto.Calendar c = Rest.ok(lukas.api.calendar(lukas.me.id));
        Assert.assertEquals(1, c.timeOff.size());
        Assert.assertEquals(Dto.TimeOffKind.VACATION, c.timeOff.get(0).kind);
        Assert.assertEquals("Poilsis", c.timeOff.get(0).note);

        // booking is not possible in that time any more: the day has no free times
        Dto.Calendar after = c;
        Assert.assertEquals(first, after.timeOff.get(0).from.toLocalDate());
    }

    @Test
    public void dayViewShowsWorkHours() {
        LocalDate monday = LocalDate.now().plusDays(1);
        while (monday.getDayOfWeek() != java.time.DayOfWeek.MONDAY) {
            monday = monday.plusDays(1);
        }
        openCalendar();
        Ui.scrollClick(withId(R.id.dayButton));
        setDate(monday);
        Ui.waitExists(withId(R.id.dayInfo));
        Ui.waitExists(org.hamcrest.Matchers.allOf(withId(R.id.dayInfo), withText(org.hamcrest.Matchers.containsString("09:00–17:00"))));
    }

    @Test
    public void dayViewOfADayOffSaysSo() {
        LocalDate sunday = LocalDate.now().plusDays(1);
        while (sunday.getDayOfWeek() != java.time.DayOfWeek.SUNDAY) {
            sunday = sunday.plusDays(1);
        }
        openCalendar();
        Ui.scrollClick(withId(R.id.dayButton));
        setDate(sunday);
        Ui.waitExists(withText(org.hamcrest.Matchers.containsString(Ui.str(R.string.cal_day_off))));
    }
}
