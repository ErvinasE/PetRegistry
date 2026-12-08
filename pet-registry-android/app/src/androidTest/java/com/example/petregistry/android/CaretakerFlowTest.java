package com.example.petregistry.android;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.intent.Intents.intending;
import static androidx.test.espresso.intent.matcher.IntentMatchers.hasAction;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.net.Uri;
import android.provider.MediaStore;
import android.widget.EditText;

import androidx.test.espresso.action.ViewActions;
import androidx.test.espresso.intent.Intents;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.petregistry.android.model.Dto;
import com.example.petregistry.android.ui.Fmt;

import org.junit.After;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

/** The caretaker's side of a reservation: status buttons, service report, photos, incidents (requirement 9). */
@RunWith(AndroidJUnit4.class)
public class CaretakerFlowTest extends BaseTest {

    private boolean intentsOn;

    @After
    public void releaseIntents() {
        if (intentsOn) {
            Intents.release();
        }
    }

    /** Anna books the dog walking service with Tomas; returns the new PENDING reservation. */
    private Dto.Reservation newReservation(int daysAhead) throws Exception {
        int tomas = Rest.login("tomas").me.id;
        return Rest.login("anna").book(1, 1, tomas, daysAhead + (int) (System.currentTimeMillis() % 15));
    }

    private Rest tomas() throws Exception {
        return Rest.login("tomas");
    }

    @Test
    public void caretakerSeesHisReservationsWithOwnerName() throws Exception {
        loginAs("tomas");
        Ui.tab(R.id.nav_reservations);
        Ui.seeInList("Šunų vedžiojimas");
        Ui.seeTextAnywhere("Anna Kazlauskienė", true);
    }

    @Test
    public void caretakerConfirmsStartsAndCompletes() throws Exception {
        Dto.Reservation r = newReservation(4);
        loginAs("tomas");
        Ui.tab(R.id.nav_reservations);
        Ui.openReservation(r.id);

        Ui.clickId(R.id.btnConfirm);
        Ui.waitFor(allOf(withId(R.id.statusBadge), withText(Ui.str(R.string.status_confirmed))));
        Ui.clickId(R.id.btnStart);
        Ui.waitFor(allOf(withId(R.id.statusBadge), withText(Ui.str(R.string.status_in_progress))));
        Ui.clickId(R.id.btnComplete);
        Ui.waitFor(allOf(withId(R.id.statusBadge), withText(Ui.str(R.string.status_completed))));
        Assert.assertEquals(Dto.ReservationStatus.COMPLETED, Rest.ok(tomas().api.reservation(r.id)).status);
    }

    @Test
    public void caretakerRejectsAPendingReservation() throws Exception {
        Dto.Reservation r = newReservation(6);
        loginAs("tomas");
        Ui.tab(R.id.nav_reservations);
        Ui.openReservation(r.id);
        Ui.clickId(R.id.btnReject);
        Ui.waitFor(allOf(withId(R.id.statusBadge), withText(Ui.str(R.string.status_rejected))));
        Assert.assertEquals(Dto.ReservationStatus.REJECTED, Rest.ok(tomas().api.reservation(r.id)).status);
    }

    @Test
    public void startButtonOnlyAfterConfirm() throws Exception {
        Dto.Reservation r = newReservation(8);
        loginAs("tomas");
        Ui.tab(R.id.nav_reservations);
        Ui.openReservation(r.id);
        Ui.waitFor(withId(R.id.btnConfirm));
        onView(withId(R.id.btnStart)).check(androidx.test.espresso.assertion.ViewAssertions.matches(
                org.hamcrest.Matchers.not(isDisplayed())));
        onView(withId(R.id.btnReport)).check(androidx.test.espresso.assertion.ViewAssertions.matches(
                org.hamcrest.Matchers.not(isDisplayed())));
    }

    @Test
    public void caretakerWritesTheReportAndAnIncident() throws Exception {
        Dto.Reservation r = newReservation(10);
        Rest t = tomas();
        t.setStatus(r.id, Dto.ReservationStatus.CONFIRMED);
        t.setStatus(r.id, Dto.ReservationStatus.IN_PROGRESS);

        loginAs("tomas");
        Ui.tab(R.id.nav_reservations);
        Ui.openReservation(r.id);
        Ui.scrollClick(withId(R.id.btnReport));

        Ui.type(R.id.actions, "Pasivaikščiojome parke");
        Ui.scrollClick(withId(R.id.fed));
        Ui.type(R.id.distance, "2.5");
        Ui.scrollClick(withId(R.id.saveButton));
        Ui.seeTextAnywhere(Ui.str(R.string.saved));

        Dto.Report saved = Rest.ok(t.api.report(r.id));
        Assert.assertEquals("Pasivaikščiojome parke", saved.actionsDescription);
        Assert.assertEquals(Boolean.TRUE, saved.fed);
        Assert.assertEquals(0, new java.math.BigDecimal("2.5").compareTo(saved.walkDistanceKm));

        // incident
        Ui.scrollClick(withId(R.id.incidentButton));
        Ui.seeStr(R.string.rep_incident_add);
        onView(isAssignableFrom(EditText.class)).inRoot(isDialog()).perform(ViewActions.replaceText("Šuo pasislėpė po suoliuku"));
        onView(withText(Ui.str(R.string.send))).inRoot(isDialog()).perform(ViewActions.click());
        Ui.waitFor(allOf(withText(org.hamcrest.Matchers.containsString("Šuo pasislėpė po suoliuku")), isDisplayed()));
        Assert.assertEquals(1, Rest.ok(t.api.report(r.id)).incidents.size());
    }

    @Test
    public void photosFromGalleryAndCameraAreUploaded() throws Exception {
        Dto.Reservation r = newReservation(12);
        Rest t = tomas();
        t.setStatus(r.id, Dto.ReservationStatus.CONFIRMED);
        t.setStatus(r.id, Dto.ReservationStatus.IN_PROGRESS);

        Context ctx = InstrumentationRegistry.getInstrumentation().getTargetContext();
        File gallery = new File(ctx.getCacheDir(), "test_gallery.jpg");
        writeJpeg(new FileOutputStream(gallery), Color.BLUE);

        Intents.init();
        intentsOn = true;
        // the gallery picker returns our file
        Intent pick = new Intent();
        pick.setData(Uri.fromFile(gallery));
        intending(hasAction(Intent.ACTION_GET_CONTENT))
                .respondWith(new Instrumentation.ActivityResult(Activity.RESULT_OK, pick));
        // the camera writes a picture into the file the app gave it
        intending(hasAction(MediaStore.ACTION_IMAGE_CAPTURE)).respondWithFunction(intent -> {
            Uri out = intent.getParcelableExtra(MediaStore.EXTRA_OUTPUT);
            try (OutputStream os = ctx.getContentResolver().openOutputStream(out)) {
                writeJpeg(os, Color.RED);
            } catch (Exception e) {
                throw new AssertionError(e);
            }
            return new Instrumentation.ActivityResult(Activity.RESULT_OK, new Intent());
        });

        loginAs("tomas");
        Ui.tab(R.id.nav_reservations);
        Ui.openReservation(r.id);
        Ui.scrollClick(withId(R.id.btnReport));

        Ui.scrollClick(withId(R.id.galleryButton));
        waitForPhotos(t, r.id, 1);
        Ui.scrollClick(withId(R.id.cameraButton));
        waitForPhotos(t, r.id, 2);
        Ui.screenshot("report_photos");
    }

    @Test
    public void ownerSeesTheReportButCannotEditIt() throws Exception {
        Dto.Reservation r = newReservation(14);
        Rest t = tomas();
        t.setStatus(r.id, Dto.ReservationStatus.CONFIRMED);
        t.setStatus(r.id, Dto.ReservationStatus.IN_PROGRESS);
        Dto.ReportRequest body = new Dto.ReportRequest();
        body.actionsDescription = "Ilgas pasivaikščiojimas";
        body.fed = true;
        Rest.ok(t.api.saveReport(r.id, body));

        loginAs("anna");
        Ui.tab(R.id.nav_reservations);
        Ui.openReservation(r.id);
        Ui.scrollClick(withId(R.id.btnReport));
        Ui.seeStr(R.string.rep_read_only);
        Ui.waitExists(withText("Ilgas pasivaikščiojimas"));
        onView(withId(R.id.saveButton)).check(androidx.test.espresso.assertion.ViewAssertions.matches(
                org.hamcrest.Matchers.not(isDisplayed())));
    }

    private static void waitForPhotos(Rest t, int reservationId, int expected) throws Exception {
        long end = System.currentTimeMillis() + 20000;
        int count = 0;
        while (System.currentTimeMillis() < end) {
            count = Rest.ok(t.api.report(reservationId)).photos.size();
            if (count >= expected) {
                return;
            }
            Ui.sleep(300);
        }
        Assert.fail("expected " + expected + " photo(s) on the server, found " + count);
    }

    private static void writeJpeg(OutputStream os, int color) throws Exception {
        Bitmap bmp = Bitmap.createBitmap(320, 200, Bitmap.Config.ARGB_8888);
        new Canvas(bmp).drawColor(color);
        bmp.compress(Bitmap.CompressFormat.JPEG, 90, os);
        os.close();
    }
}
