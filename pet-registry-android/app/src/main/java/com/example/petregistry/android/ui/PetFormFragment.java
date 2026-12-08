package com.example.petregistry.android.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.petregistry.android.R;
import com.example.petregistry.android.databinding.FragmentPetFormBinding;
import com.example.petregistry.android.model.Dto;
import com.google.android.material.textfield.TextInputLayout;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Add or change a pet (owner). With an id in the arguments it is "change" (PUT /api/pets/{id}) and a Delete
 * button appears; without an id it is "add" (POST /api/pets). The server refuses to delete a pet that has
 * reservations (409): its message is shown as it is.
 */
public class PetFormFragment extends BaseFragment {

    private static final String ARG_ID = "id";

    private FragmentPetFormBinding b;
    private Choice<Dto.Species> species;
    private Choice<Dto.PetSize> size;
    private LocalDate birthDate;
    private Integer petId;
    private final Map<String, TextInputLayout> inputs = new LinkedHashMap<>();

    public static PetFormFragment create(@Nullable Integer petId) {
        PetFormFragment f = new PetFormFragment();
        Bundle args = new Bundle();
        if (petId != null) {
            args.putInt(ARG_ID, petId);
        }
        f.setArguments(args);
        return f;
    }

    @Override
    protected String screenTitle() {
        return getString(petId == null ? R.string.pet_new : R.string.pet_edit);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        Bundle args = requireArguments();
        petId = args.containsKey(ARG_ID) ? args.getInt(ARG_ID) : null;
        b = FragmentPetFormBinding.inflate(inflater, container, false);
        inputs.put("name", b.nameLayout);
        inputs.put("species", b.speciesLayout);
        inputs.put("size", b.sizeLayout);
        inputs.put("weightKg", b.weightKgLayout);
        inputs.put("notes", b.notesLayout);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        species = new Choice<Dto.Species>(requireContext(), b.species)
                .set(Arrays.asList(Dto.Species.values()), s -> Labels.species(requireContext(), s), null);
        size = new Choice<Dto.PetSize>(requireContext(), b.size)
                .set(Arrays.asList(Dto.PetSize.values()), s -> Labels.size(requireContext(), s), null);

        b.birthDate.setOnClickListener(v -> Pickers.date(requireContext(),
                birthDate == null ? LocalDate.now().minusYears(2) : birthDate, d -> {
                    birthDate = d;
                    showBirthDate();
                }));
        b.birthClear.setOnClickListener(v -> {
            birthDate = null;
            showBirthDate();
        });
        b.saveButton.setOnClickListener(v -> save());
        b.deleteButton.setOnClickListener(v -> confirmDelete(this::delete));

        if (petId != null) {
            b.deleteButton.setVisibility(View.VISIBLE);
            load(api().pet(petId), this::fill);
        }
        showBirthDate();
    }

    private void fill(Dto.Pet pet) {
        b.name.setText(pet.name);
        species.selectValue(pet.species);
        size.selectValue(pet.size);
        b.weight.setText(pet.weightKg == null ? "" : pet.weightKg.stripTrailingZeros().toPlainString());
        b.notes.setText(pet.notes == null ? "" : pet.notes);
        birthDate = pet.birthDate;
        showBirthDate();
    }

    private void showBirthDate() {
        b.birthDate.setText(birthDate == null ? getString(R.string.pet_birth_pick) : Fmt.date(birthDate));
    }

    private void save() {
        Dto.PetRequest body = new Dto.PetRequest();
        body.name = text(b.name);
        body.species = species.value();
        body.size = size.value();
        body.birthDate = birthDate;
        body.notes = text(b.notes);
        String weight = text(b.weight).replace(',', '.');
        if (!weight.isEmpty()) {
            try {
                body.weightKg = new BigDecimal(weight);
            } catch (NumberFormatException e) {
                b.weightKgLayout.setError(getString(R.string.error_number));
                return;
            }
        }
        main().hideKeyboard();
        b.saveButton.setEnabled(false);
        retrofit2.Call<Dto.Pet> call = petId == null ? api().createPet(body) : api().updatePet(petId, body);
        load(call, pet -> {
            snack(R.string.saved);
            main().pop();
        }, error -> {
            b.saveButton.setEnabled(true);
            showFieldErrors(error, inputs);
        });
    }

    private void delete() {
        load(api().deletePet(petId), v -> {
            snack(R.string.deleted);
            main().pop();
        });
    }

    private static String text(EditText edit) {
        return edit.getText() == null ? "" : edit.getText().toString().trim();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
