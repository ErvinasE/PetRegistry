package com.example.petregistry.android;

import static androidx.test.espresso.matcher.ViewMatchers.withId;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.petregistry.android.model.Dto;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Own profile: owner and caretaker (requirement 2), and the public profile of a caretaker with comments (requirement 12). */
@RunWith(AndroidJUnit4.class)
public class ProfileTest extends BaseTest {

    @Test
    public void ownerEditsTheAddress() throws Exception {
        String address = "Kaunas, Laisvės al. " + (System.currentTimeMillis() % 100);
        loginAs("anna");
        Ui.tab(R.id.nav_profile);
        Ui.waitFor(withId(R.id.firstName));
        Ui.type(R.id.address, address);
        Ui.scrollClick(withId(R.id.saveButton));
        Ui.seeTextAnywhere(Ui.str(R.string.profile_saved));
        Assert.assertEquals(address, Rest.ok(Rest.login("anna").api.me()).address);
    }

    @Test
    public void ownerSeesHisOwnData() {
        loginAs("anna");
        Ui.tab(R.id.nav_profile);
        Ui.waitFor(withId(R.id.firstName));
        Ui.seeTextAnywhere(Ui.str(R.string.role_pet_owner), true);
    }

    @Test
    public void invalidPhoneShowsTheServerMessageUnderTheField() {
        loginAs("anna");
        Ui.tab(R.id.nav_profile);
        Ui.waitFor(withId(R.id.firstName));
        Ui.type(R.id.phone, "123");
        Ui.scrollClick(withId(R.id.saveButton));
        Ui.seeFieldError(R.id.phoneLayout);
    }

    @Test
    public void caretakerEditsTheBioAndExperience() throws Exception {
        String bio = "Mėgstu šunis " + (System.currentTimeMillis() % 1000);
        loginAs("lukas");
        Ui.tab(R.id.nav_profile);
        Ui.waitExists(withId(R.id.bio));
        Ui.type(R.id.bio, bio);
        Ui.type(R.id.experience, "7");
        Ui.scrollClick(withId(R.id.saveButton));
        Ui.seeTextAnywhere(Ui.str(R.string.profile_saved));
        Dto.UserResponse me = Rest.ok(Rest.login("lukas").api.me());
        Assert.assertEquals(bio, me.bio);
        Assert.assertEquals((Object) Integer.valueOf(7), (Object) me.experienceYears);
    }

    @Test
    public void caretakerKeepsTheCompanyAfterSavingTheProfile() throws Exception {
        Dto.UserResponse before = Rest.ok(Rest.login("tomas").api.me());
        loginAs("tomas");
        Ui.tab(R.id.nav_profile);
        Ui.waitExists(withId(R.id.bio));
        Ui.scrollClick(withId(R.id.saveButton));
        Ui.seeTextAnywhere(Ui.str(R.string.profile_saved));
        Dto.UserResponse after = Rest.ok(Rest.login("tomas").api.me());
        Assert.assertEquals(before.companyId, after.companyId);
        Assert.assertEquals(before.role, after.role);
    }

    @Test
    public void passwordStillWorksAfterSavingTheProfile() throws Exception {
        loginAs("anna");
        Ui.tab(R.id.nav_profile);
        Ui.waitFor(withId(R.id.firstName));
        Ui.scrollClick(withId(R.id.saveButton));
        Ui.seeTextAnywhere(Ui.str(R.string.profile_saved));
        Rest.login("anna");         // throws when the old password no longer works
    }
}
