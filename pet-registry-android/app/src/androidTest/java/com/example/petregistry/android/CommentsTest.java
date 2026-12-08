package com.example.petregistry.android;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;

import android.widget.EditText;

import androidx.test.espresso.action.ViewActions;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.petregistry.android.model.Dto;
import com.example.petregistry.android.ui.Fmt;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/** The public profile of a caretaker: reviews and the tree of comments with replies (requirement 12). */
@RunWith(AndroidJUnit4.class)
public class CommentsTest extends BaseTest {

    private Dto.Reservation reservation() throws Exception {
        Rest anna = Rest.login("anna");
        return anna.book(1, 1, Rest.login("tomas").me.id, 38 + (int) (System.currentTimeMillis() % 15));
    }

    private void openProviderProfile(Dto.Reservation r) {
        Ui.tab(R.id.nav_reservations);
        Ui.openReservation(r.id);
        Ui.scrollClick(withId(R.id.btnProfile));
        Ui.waitFor(withId(R.id.name));
    }

    @Test
    public void ownerSeesTheCaretakerProfileWithoutContactData() throws Exception {
        Dto.Reservation r = reservation();
        loginAs("anna");
        openProviderProfile(r);
        Ui.seeTextAnywhere("Tomas Petraitis", true);
        Ui.screenshot("provider_profile");
        onView(withText(org.hamcrest.Matchers.containsString("@")))
                .check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist());
    }

    @Test
    public void ownerWritesACommentAndTheCaretakerReplies() throws Exception {
        Dto.Reservation r = reservation();
        String text = "Puikus prižiūrėtojas " + (System.currentTimeMillis() % 1000);
        String reply = "Ačiū už atsiliepimą " + (System.currentTimeMillis() % 1000);

        loginAs("anna");
        openProviderProfile(r);
        Ui.scrollClick(withId(R.id.addComment));
        Ui.seeStr(R.string.cm_write);
        onView(isAssignableFrom(EditText.class)).inRoot(isDialog()).perform(ViewActions.replaceText(text));
        onView(withText(Ui.str(R.string.send))).inRoot(isDialog()).perform(ViewActions.click());
        Ui.waitExists(withText(text));

        // the caretaker answers (through the same screen, as the caretaker)
        Rest tomas = Rest.login("tomas");
        List<Dto.Comment> comments = Rest.ok(tomas.api.caretakerComments(tomas.me.id));
        Dto.Comment mine = null;
        for (Dto.Comment c : comments) {
            if (text.equals(c.body)) {
                mine = c;
            }
        }
        Assert.assertNotNull("the comment is not on the server", mine);
        Rest.ok(tomas.api.addCaretakerComment(tomas.me.id, new Dto.CommentRequest(reply, mine.id)));

        // reload the profile: the reply is drawn under the comment
        scenario.recreate();
        Ui.waitFor(withId(R.id.name));
        Ui.waitExists(withText(text));
        Ui.waitExists(withText(reply));
        Ui.screenshot("comment_tree");
    }

    @Test
    public void ownerRepliesToAComment() throws Exception {
        Dto.Reservation r = reservation();
        Rest tomas = Rest.login("tomas");
        String text = "Klausimas apie kainą " + (System.currentTimeMillis() % 1000);
        Rest.ok(tomas.api.addCaretakerComment(tomas.me.id, new Dto.CommentRequest(text, null)));
        String reply = "Kiek kainuoja?" + (System.currentTimeMillis() % 1000);

        loginAs("anna");
        openProviderProfile(r);
        Ui.waitExists(withText(text));
        // the reply button of the row of that comment
        onView(allOf(withId(R.id.replyButton), androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA(
                allOf(withId(R.id.commentRoot), androidx.test.espresso.matcher.ViewMatchers.hasDescendant(withText(text))))))
                .perform(ViewActions.scrollTo(), ViewActions.click());
        Ui.seeStr(R.string.cm_reply);
        onView(isAssignableFrom(EditText.class)).inRoot(isDialog()).perform(ViewActions.replaceText(reply));
        onView(withText(Ui.str(R.string.send))).inRoot(isDialog()).perform(ViewActions.click());
        Ui.waitExists(withText(reply));
    }
}
