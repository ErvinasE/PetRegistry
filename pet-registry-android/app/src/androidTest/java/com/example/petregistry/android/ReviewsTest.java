package com.example.petregistry.android;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.petregistry.android.model.Dto;
import com.example.petregistry.android.ui.Fmt;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/** Reviews after a COMPLETED reservation (requirement 11): the owner rates the caretaker and the company, the caretaker rates the owner. */
@RunWith(AndroidJUnit4.class)
public class ReviewsTest extends BaseTest {

    private Dto.Reservation completed(int daysAhead) throws Exception {
        Rest anna = Rest.login("anna");
        Rest tomas = Rest.login("tomas");
        Dto.Reservation r = anna.book(1, 1, tomas.me.id, daysAhead + (int) (System.currentTimeMillis() % 15));
        tomas.setStatus(r.id, Dto.ReservationStatus.CONFIRMED);
        tomas.setStatus(r.id, Dto.ReservationStatus.IN_PROGRESS);
        tomas.setStatus(r.id, Dto.ReservationStatus.COMPLETED);
        return r;
    }

    @Test
    public void noReviewButtonBeforeTheServiceIsDone() throws Exception {
        Rest anna = Rest.login("anna");
        Dto.Reservation r = anna.book(1, 1, Rest.login("tomas").me.id, 30 + (int) (System.currentTimeMillis() % 10));
        loginAs("anna");
        Ui.tab(R.id.nav_reservations);
        Ui.openReservation(r.id);
        Ui.waitFor(withId(R.id.statusBadge));
        Ui.sleep(1500);         // the button is decided after two server answers
        onView(withId(R.id.btnReview)).check(androidx.test.espresso.assertion.ViewAssertions.matches(
                org.hamcrest.Matchers.not(isDisplayed())));
    }

    @Test
    public void ownerReviewsOnceAndThenTheButtonIsGone() throws Exception {
        Dto.Reservation r = completed(32);
        Rest anna = Rest.login("anna");
        List<Dto.ReviewTarget> targets = Rest.ok(anna.api.reviewTargets(r.id));
        Assert.assertEquals(2, targets.size());

        loginAs("anna");
        Ui.tab(R.id.nav_reservations);
        Ui.openReservation(r.id);

        // first the caretaker
        Ui.scrollClick(withId(R.id.btnReview));
        Ui.choose(R.id.target, targets.get(0).name);
        onView(withId(R.id.rating)).perform(Ui.setRating(4));
        Ui.type(R.id.comment, "Gerai pasirūpino");
        Ui.scrollClick(withId(R.id.sendButton));
        Ui.waitExists(androidx.test.espresso.matcher.ViewMatchers.withText(Ui.str(R.string.res_reviews)));

        List<Dto.Review> mine = Rest.ok(anna.api.reservationReviews(r.id));
        int count = 0;
        for (Dto.Review x : mine) {
            if (x.authorId.equals(anna.me.id)) {
                count++;
            }
        }
        Assert.assertEquals(1, count);

        // the server allows one review per author and reservation: no more button
        Ui.sleep(1500);
        onView(withId(R.id.btnReview)).check(androidx.test.espresso.assertion.ViewAssertions.matches(
                org.hamcrest.Matchers.not(isDisplayed())));
    }

    @Test
    public void caretakerReviewsTheOwnerWithPetBehavior() throws Exception {
        Dto.Reservation r = completed(34);
        Rest tomas = Rest.login("tomas");
        loginAs("tomas");
        Ui.tab(R.id.nav_reservations);
        Ui.openReservation(r.id);
        Ui.scrollClick(withId(R.id.btnReview));
        Ui.waitFor(withId(R.id.target));
        onView(withId(R.id.rating)).perform(Ui.setRating(5));
        Ui.waitExists(withId(R.id.behavior));
        onView(withId(R.id.behavior)).perform(Ui.setRating(3));
        Ui.type(R.id.comment, "Mielas šeimininkas");
        Ui.scrollClick(withId(R.id.sendButton));
        Ui.waitExists(androidx.test.espresso.matcher.ViewMatchers.withText(Ui.str(R.string.res_reviews)));

        boolean found = false;
        for (Dto.Review x : Rest.ok(tomas.api.reservationReviews(r.id))) {
            if (x.authorId.equals(tomas.me.id)) {
                found = true;
                Assert.assertEquals((Object) Integer.valueOf(5), (Object) x.rating);
                Assert.assertEquals((Object) Integer.valueOf(3), (Object) x.petBehaviorRating);
            }
        }
        Assert.assertTrue(found);
    }

    @Test
    public void reviewWithoutChoosingWhoIsRejected() throws Exception {
        Dto.Reservation r = completed(36);
        loginAs("anna");
        Ui.tab(R.id.nav_reservations);
        Ui.openReservation(r.id);
        Ui.scrollClick(withId(R.id.btnReview));
        Ui.waitFor(withId(R.id.target));
        Ui.scrollClick(withId(R.id.sendButton));
        Ui.seeTextAnywhere(Ui.str(R.string.review_pick_target));
    }
}
