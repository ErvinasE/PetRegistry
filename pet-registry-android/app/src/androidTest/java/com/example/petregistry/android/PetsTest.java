package com.example.petregistry.android;

import static androidx.test.espresso.matcher.ViewMatchers.withId;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.petregistry.android.model.Dto;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/** The pets of the owner: create, edit, delete, validation (requirement 5). */
@RunWith(AndroidJUnit4.class)
public class PetsTest extends BaseTest {

    @Test
    public void ownerSeesOwnPetsOnly() {
        loginAs("anna");
        Ui.tab(R.id.nav_pets);
        Ui.seeInList("Reksas");
        Ui.seeInList("Murka");
        Ui.notInList("Bimas");          // a pet of another owner
        Ui.screenshot("pets_list");
    }

    @Test
    public void addEditAndDeleteAPet() throws Exception {
        String name = "Testukas" + (System.currentTimeMillis() % 10000);
        loginAs("anna");
        Ui.tab(R.id.nav_pets);
        Ui.clickId(R.id.fab);

        // add
        Ui.type(R.id.name, name);
        Ui.choose(R.id.species, Ui.str(R.string.species_rodent));
        Ui.choose(R.id.size, Ui.str(R.string.size_small));
        Ui.type(R.id.weight, "1.5");
        Ui.type(R.id.notes, "Mėgsta morkas");
        Ui.scrollClick(withId(R.id.saveButton));
        Ui.waitFor(withId(R.id.list));
        Ui.seeInList(name);

        // the server has it
        Dto.Pet saved = findPet(name);
        Assert.assertEquals(Dto.Species.RODENT, saved.species);
        Assert.assertEquals(Dto.PetSize.SMALL, saved.size);
        Assert.assertEquals("Mėgsta morkas", saved.notes);

        // edit
        Ui.clickInList(name);
        Ui.type(R.id.name, name + "X");
        Ui.type(R.id.weight, "2");
        Ui.screenshot("pet_edit_before_save");
        Ui.scrollClick(withId(R.id.saveButton));
        Ui.screenshot("pet_edit_after_save");
        Ui.waitFor(withId(R.id.list));
        Ui.seeInList(name + "X");
        Assert.assertEquals(0, new java.math.BigDecimal("2").compareTo(findPet(name + "X").weightKg));

        // delete (with confirmation)
        Ui.clickInList(name + "X");
        Ui.scrollClick(withId(R.id.deleteButton));
        Ui.seeStr(R.string.confirm_delete_title);
        Ui.clickStr(R.string.delete);
        Ui.waitFor(withId(R.id.list));
        Ui.notInList(name + "X");
    }

    @Test
    public void emptyNameIsRejectedWithAMessageFromTheServer() {
        loginAs("anna");
        Ui.tab(R.id.nav_pets);
        Ui.clickId(R.id.fab);
        Ui.choose(R.id.species, Ui.str(R.string.species_cat));
        Ui.choose(R.id.size, Ui.str(R.string.size_small));
        Ui.scrollClick(withId(R.id.saveButton));
        // still on the form, with a message
        Ui.waitFor(withId(R.id.saveButton));
        Ui.seeFieldError(R.id.nameLayout);
        Ui.screenshot("pets_validation");
    }

    @Test
    public void cancelDeletionKeepsThePet() throws Exception {
        loginAs("anna");
        Ui.tab(R.id.nav_pets);
        Ui.clickInList("Murka");
        Ui.scrollClick(withId(R.id.deleteButton));
        Ui.seeStr(R.string.confirm_delete_title);
        Ui.clickStr(R.string.cancel);
        Ui.waitFor(withId(R.id.saveButton));
        Assert.assertNotNull(findPet("Murka"));
    }

    private Dto.Pet findPet(String name) throws Exception {
        List<Dto.Pet> pets = Rest.ok(Rest.login("anna").api.pets());
        for (Dto.Pet p : pets) {
            if (name.equals(p.name)) {
                return p;
            }
        }
        throw new AssertionError("pet not found on the server: " + name);
    }
}
