package com.example.petregistry.android.ui;

import com.example.petregistry.android.R;
import com.example.petregistry.android.model.Dto;

import java.util.ArrayList;
import java.util.List;

/**
 * "Mano augintiniai" (owner). GET /api/pets: the server returns only the pets of the logged-in owner,
 * so the app does not filter anything by itself (the role limits what you SEE, requirement 3).
 */
public class PetsFragment extends BaseListFragment {

    @Override
    protected String screenTitle() {
        return getString(R.string.pets_title);
    }

    @Override
    protected int emptyTextRes() {
        return R.string.pets_empty;
    }

    @Override
    protected boolean hasFab() {
        return true;
    }

    @Override
    protected void onFabClick() {
        main().push(PetFormFragment.create(null));
    }

    @Override
    protected void reload() {
        startLoading();
        load(api().pets(), pets -> {
            List<RowAdapter.Row> rows = new ArrayList<>();
            for (Dto.Pet pet : pets) {
                String details = Labels.species(requireContext(), pet.species) + " · "
                        + Labels.size(requireContext(), pet.size) + " · " + pet.weightKg.stripTrailingZeros().toPlainString() + " kg";
                String born = pet.birthDate == null ? null : getString(R.string.pet_born, Fmt.date(pet.birthDate));
                rows.add(new RowAdapter.Row(pet, pet.name).subtitle(details).meta(born));
            }
            showRows(rows);
        }, error -> {
            stopLoading();
            showError(error);
        });
    }

    @Override
    protected void onRowClick(RowAdapter.Row row) {
        main().push(PetFormFragment.create(((Dto.Pet) row.tag).id));
    }
}
