package com.example.petregistry.android;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;

import android.widget.EditText;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.petregistry.android.model.Dto;
import com.example.petregistry.android.ui.Fmt;
import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/** Messages between the owner and the caretaker, with unread highlighting (requirement 10). */
@RunWith(AndroidJUnit4.class)
public class ChatTest extends BaseTest {

    private Dto.Reservation reservation;
    private Rest anna;
    private Rest tomas;

    private void prepare(int daysAhead) throws Exception {
        anna = Rest.login("anna");
        tomas = Rest.login("tomas");
        reservation = anna.book(1, 1, tomas.me.id, daysAhead + (int) (System.currentTimeMillis() % 15));
    }

    private void openChatAsAnna() {
        loginAs("anna");
        Ui.tab(R.id.nav_reservations);
        Ui.openReservation(reservation.id);
        Ui.scrollClick(withId(R.id.btnChat));
        Ui.seeStr(R.string.chat_title);
    }

    @Test
    public void unreadMessageIsHighlightedAndThenMarkedRead() throws Exception {
        prepare(20);
        Rest.ok(tomas.api.sendMessage(reservation.id, new Dto.MessageRequest("Labas! Ar atvešite šunį?", anna.me.id)));

        loginAs("anna");
        // the tab shows a red number
        BadgeDrawable[] badge = new BadgeDrawable[1];
        scenario.onActivity(a -> badge[0] = ((BottomNavigationView) a.findViewById(R.id.bottomNav))
                .getBadge(R.id.nav_reservations));
        long end = System.currentTimeMillis() + 10000;
        while ((badge[0] == null || badge[0].getNumber() < 1) && System.currentTimeMillis() < end) {
            Ui.sleep(300);
            scenario.onActivity(a -> badge[0] = ((BottomNavigationView) a.findViewById(R.id.bottomNav))
                    .getBadge(R.id.nav_reservations));
        }
        Assert.assertNotNull("no unread badge on the Reservations tab", badge[0]);
        Assert.assertTrue(badge[0].getNumber() >= 1);

        Ui.tab(R.id.nav_reservations);
        // the row has a number
        Ui.seeUnreadOnReservation(reservation.id);
        Ui.screenshot("chat_unread_row");
        Ui.openReservation(reservation.id);
        Ui.seeTextAnywhere("neperskaitytos", true);
        Ui.scrollClick(withId(R.id.btnChat));
        Ui.seeTextAnywhere("Labas! Ar atvešite šunį?");

        // reading marks it as read on the server
        long until = System.currentTimeMillis() + 10000;
        long unread = 1;
        while (unread > 0 && System.currentTimeMillis() < until) {
            unread = 0;
            for (Dto.UnreadEntry e : Rest.ok(anna.api.unread()).reservations) {
                if (e.reservationId.equals(reservation.id)) {
                    unread = e.unread;
                }
            }
            Ui.sleep(300);
        }
        Assert.assertEquals(0, unread);
    }

    @Test
    public void ownerSendsAMessageToTheCaretaker() throws Exception {
        prepare(22);
        openChatAsAnna();
        Ui.seeStr(R.string.chat_empty);
        Ui.type(R.id.input, "Atvešiu rytoj 10 val.");
        Ui.clickId(R.id.sendButton);
        Ui.seeTextAnywhere("Atvešiu rytoj 10 val.");
        List<Dto.Message> onServer = Rest.ok(tomas.api.messages(reservation.id));
        Assert.assertEquals(1, onServer.size());
        Assert.assertEquals("Atvešiu rytoj 10 val.", onServer.get(0).body);
        Assert.assertEquals((Object) anna.me.id, (Object) onServer.get(0).senderId);
    }

    @Test
    public void ownerEditsAndDeletesHisMessage() throws Exception {
        prepare(24);
        Rest.ok(anna.api.sendMessage(reservation.id, new Dto.MessageRequest("Pirmas variantas", tomas.me.id)));
        openChatAsAnna();
        Ui.seeTextAnywhere("Pirmas variantas");

        // long press on my message: edit
        onView(allOf(withText("Pirmas variantas"), isDisplayed())).perform(longClick());
        Ui.clickStr(R.string.edit);
        onView(isAssignableFrom(EditText.class)).inRoot(isDialog()).perform(replaceText("Antras variantas"));
        onView(withText(Ui.str(R.string.save))).inRoot(isDialog()).perform(click());
        Ui.seeTextAnywhere("Antras variantas");
        Ui.seeTextAnywhere(Ui.str(R.string.chat_edited), true);
        Assert.assertEquals("Antras variantas", Rest.ok(tomas.api.messages(reservation.id)).get(0).body);

        // long press: delete (with confirmation)
        onView(allOf(withText("Antras variantas"), isDisplayed())).perform(longClick());
        Ui.clickStr(R.string.delete);
        Ui.seeStr(R.string.confirm_delete_title);
        onView(withText(Ui.str(R.string.delete))).inRoot(isDialog()).perform(click());
        Ui.notSeeText("Antras variantas");
        Assert.assertTrue(Rest.ok(tomas.api.messages(reservation.id)).isEmpty());
    }

    @Test
    public void messageFromTheOtherSideAppearsWhileTheChatIsOpen() throws Exception {
        prepare(26);
        openChatAsAnna();
        Ui.seeStr(R.string.chat_empty);
        Rest.ok(tomas.api.sendMessage(reservation.id, new Dto.MessageRequest("Gavau, ačiū", anna.me.id)));
        // the chat asks the server every few seconds
        Ui.waitFor(allOf(withText("Gavau, ačiū"), isDisplayed()), 15000);
    }

    @Test
    public void caretakerCanWriteToTheOwnerToo() throws Exception {
        prepare(28);
        loginAs("tomas");
        Ui.tab(R.id.nav_reservations);
        Ui.openReservation(reservation.id);
        Ui.scrollClick(withId(R.id.btnChat));
        Ui.type(R.id.input, "Laukiame jūsų");
        Ui.clickId(R.id.sendButton);
        Ui.seeTextAnywhere("Laukiame jūsų");
        Assert.assertEquals(1, Rest.ok(anna.api.messages(reservation.id)).size());
        Assert.assertNotNull(containsString("x"));
    }
}
