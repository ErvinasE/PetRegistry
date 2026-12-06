package com.example.petregistry.android.ui;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.lifecycle.ViewModelProvider;

import com.example.petregistry.android.R;
import com.example.petregistry.android.databinding.DialogFiltersBinding;
import com.example.petregistry.android.databinding.HeaderServicesBinding;
import com.example.petregistry.android.model.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Search the services (requirement 6): filters, free time on a date, distance from the device, sorting.
 * Everything is done by the server: GET /api/services?type=...&city=...&sort=price&dir=asc.
 * The filter values live in a SearchViewModel, so a rotation does not clear them.
 */
public class ServicesFragment extends BaseListFragment {

    private static final String[] SORT_KEYS = {"title", "price", "distance", "rating", "popularity"};

    private SearchViewModel vm;
    private HeaderServicesBinding header;
    private Choice<String> sortChoice;
    private DialogFiltersBinding dialogB;       // the filter dialog while it is open
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pendingSearch;

    // The system asks the user "allow location?"; the answer arrives here.
    private final ActivityResultLauncher<String[]> permissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (LocationHelper.hasPermission(requireContext())) {
                    fetchLocation();
                } else {
                    vm.useLocation = false;
                    updateLocationInfo();
                    snack(R.string.location_denied);
                }
            });

    @Override
    protected String screenTitle() {
        return getString(R.string.services_title);
    }

    @Override
    protected int emptyTextRes() {
        return R.string.services_empty;
    }

    @Override
    protected void setupHeader(LinearLayout container) {
        vm = new ViewModelProvider(requireActivity()).get(SearchViewModel.class);
        header = HeaderServicesBinding.inflate(LayoutInflater.from(requireContext()), container, true);

        header.searchTitle.setText(vm.title);
        header.searchTitle.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                vm.title = s.toString();
                // wait a little while the user types, then search once
                handler.removeCallbacks(pendingSearch == null ? () -> { } : pendingSearch);
                pendingSearch = () -> {
                    if (alive()) {
                        reload();
                    }
                };
                handler.postDelayed(pendingSearch, 400);
            }
        });

        List<String> keys = Arrays.asList(SORT_KEYS);
        sortChoice = new Choice<String>(requireContext(), header.sortBy)
                .set(keys, this::sortLabel, null)
                .onChange(key -> {
                    vm.sort = key;
                    if ("distance".equals(key) && !vm.useLocation) {
                        enableLocation();       // sorting by distance needs the position of the device
                    }
                    reload();
                });
        sortChoice.selectValue(vm.sort);

        header.directionButton.setText(vm.ascending ? R.string.search_asc : R.string.search_desc);
        header.directionButton.setOnClickListener(v -> {
            vm.ascending = !vm.ascending;
            header.directionButton.setText(vm.ascending ? R.string.search_asc : R.string.search_desc);
            reload();
        });
        header.filtersButton.setOnClickListener(v -> showFilters());
        updateFiltersButton();
    }

    private String sortLabel(String key) {
        switch (key) {
            case "price":
                return getString(R.string.sort_price);
            case "distance":
                return getString(R.string.sort_distance);
            case "rating":
                return getString(R.string.sort_rating);
            case "popularity":
                return getString(R.string.sort_popularity);
            default:
                return getString(R.string.sort_title);
        }
    }

    private void updateFiltersButton() {
        int n = vm.activeFilters();
        header.filtersButton.setText(n == 0 ? getString(R.string.search_filters)
                : getString(R.string.search_filters_n, n));
    }

    @Override
    protected void reload() {
        if (lb == null) {
            return;
        }
        startLoading();
        load(api().services(vm.toQuery()), services -> {
            Context c = requireContext();
            List<RowAdapter.Row> rows = new ArrayList<>();
            for (Dto.CareService s : services) {
                StringBuilder meta = new StringBuilder();
                meta.append(Labels.type(c, s.type)).append(" · ").append(Fmt.duration(c, s.durationMinutes))
                        .append(" · ").append(Fmt.rating(c, s.companyRating));
                if (s.distanceKm != null) {
                    meta.append(" · ").append(c.getString(R.string.distance_format, s.distanceKm));
                }
                rows.add(new RowAdapter.Row(s, s.title)
                        .subtitle(s.companyName + " · " + s.city)
                        .meta(meta.toString())
                        .badge(Fmt.money(c, s.price), c.getColor(R.color.brand)));
            }
            showRows(rows);
        }, error -> {
            stopLoading();
            showError(error);
        });
    }

    @Override
    protected void onRowClick(RowAdapter.Row row) {
        main().push(ServiceDetailFragment.create(((Dto.CareService) row.tag).id));
    }

    // ---------------------------------------------------------------------------------------------
    // the filter dialog
    // ---------------------------------------------------------------------------------------------

    private void showFilters() {
        DialogFiltersBinding d = DialogFiltersBinding.inflate(LayoutInflater.from(requireContext()));
        dialogB = d;
        Context c = requireContext();
        String any = getString(R.string.any);

        Choice<Dto.ServiceType> type = new Choice<Dto.ServiceType>(c, d.fType)
                .set(Arrays.asList(Dto.ServiceType.values()), t -> Labels.type(c, t), any);
        type.selectValue(vm.type);
        Choice<Dto.Species> species = new Choice<Dto.Species>(c, d.fSpecies)
                .set(Arrays.asList(Dto.Species.values()), s -> Labels.species(c, s), any);
        species.selectValue(vm.species);
        Choice<Dto.PetSize> size = new Choice<Dto.PetSize>(c, d.fSize)
                .set(Arrays.asList(Dto.PetSize.values()), s -> Labels.size(c, s), any);
        size.selectValue(vm.size);
        Choice<Dto.ServiceLocation> location = new Choice<Dto.ServiceLocation>(c, d.fLocation)
                .set(Arrays.asList(Dto.ServiceLocation.values()), l -> Labels.location(c, l), any);
        location.selectValue(vm.location);
        Choice<Double> rating = new Choice<Double>(c, d.fMinRating)
                .set(Arrays.asList(3.0, 3.5, 4.0, 4.5), r -> String.format(Locale.US, "%.1f ★ +", r), any);
        rating.selectValue(vm.minRating);

        d.fCity.setText(vm.city);
        d.fMinPrice.setText(vm.minPrice == null ? "" : vm.minPrice.toPlainString());
        d.fMaxPrice.setText(vm.maxPrice == null ? "" : vm.maxPrice.toPlainString());
        d.fMinDuration.setText(vm.minDuration == null ? "" : String.valueOf(vm.minDuration));
        d.fMaxDuration.setText(vm.maxDuration == null ? "" : String.valueOf(vm.maxDuration));
        d.fMaxDistance.setText(vm.maxDistanceKm == null ? "" : trim(vm.maxDistanceKm));

        // the date and the time are kept in these two fields until the user presses "Taikyti"
        final LocalDate[] date = {vm.date};
        final LocalTime[] time = {vm.time};
        Runnable showDateTime = () -> {
            d.fDate.setText(date[0] == null ? getString(R.string.filter_pick_date) : Fmt.date(date[0]));
            d.fTime.setText(time[0] == null ? getString(R.string.filter_pick_time) : Fmt.time(time[0]));
        };
        showDateTime.run();
        d.fDate.setOnClickListener(v -> Pickers.date(c, date[0] == null ? LocalDate.now().plusDays(1) : date[0], x -> {
            date[0] = x;
            showDateTime.run();
        }));
        d.fTime.setOnClickListener(v -> Pickers.time(c, time[0], x -> {
            time[0] = x;
            if (date[0] == null) {
                date[0] = LocalDate.now().plusDays(1);
            }
            showDateTime.run();
        }));
        d.fDateClear.setOnClickListener(v -> {
            date[0] = null;
            time[0] = null;
            showDateTime.run();
        });

        d.fUseLocation.setChecked(vm.useLocation && vm.lat != null);
        d.fUseLocation.setOnCheckedChangeListener((button, checked) -> {
            if (checked && !(vm.useLocation && vm.lat != null)) {
                enableLocation();
            } else if (!checked) {
                vm.useLocation = false;
                updateLocationInfo();
            }
        });
        updateLocationInfo();

        androidx.appcompat.app.AlertDialog dialog = dialog()
                .setTitle(R.string.search_filters)
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancel, null)
                .setNeutralButton(R.string.filter_clear_all, null)
                .setPositiveButton(R.string.filter_apply, null)
                .create();
        dialog.setOnDismissListener(x -> dialogB = null);
        dialog.show();

        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            vm.type = type.value();
            vm.species = species.value();
            vm.size = size.value();
            vm.location = location.value();
            vm.minRating = rating.value();
            vm.city = text(d.fCity);
            vm.minPrice = decimal(d.fMinPrice);
            vm.maxPrice = decimal(d.fMaxPrice);
            vm.minDuration = integer(d.fMinDuration);
            vm.maxDuration = integer(d.fMaxDuration);
            vm.maxDistanceKm = d.fUseLocation.isChecked() ? valueOrNull(decimal(d.fMaxDistance)) : null;
            vm.date = date[0];
            vm.time = date[0] == null ? null : time[0];
            if (!d.fUseLocation.isChecked()) {
                vm.useLocation = false;
            }
            dialog.dismiss();
            updateFiltersButton();
            reload();
        });
        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            vm.clearFilters();
            dialog.dismiss();
            updateFiltersButton();
            reload();
        });
    }

    // ---------------------------------------------------------------------------------------------
    // location (distance search)
    // ---------------------------------------------------------------------------------------------

    private void enableLocation() {
        if (LocationHelper.hasPermission(requireContext())) {
            fetchLocation();
        } else {
            permissionLauncher.launch(LocationHelper.permissions());
        }
    }

    private void fetchLocation() {
        LocationHelper.current(requireContext(), location -> {
            if (!alive()) {
                return;
            }
            if (location == null) {
                vm.useLocation = false;
                snack(R.string.location_unknown);
            } else {
                vm.useLocation = true;
                vm.lat = location.getLatitude();
                vm.lng = location.getLongitude();
            }
            updateLocationInfo();
            updateFiltersButton();
            if (dialogB == null) {
                reload();       // the filter dialog is closed (sort by distance): search at once
            }
        });
    }

    private void updateLocationInfo() {
        if (dialogB == null) {
            return;
        }
        boolean on = vm.useLocation && vm.lat != null;
        if (dialogB.fUseLocation.isChecked() != on) {
            dialogB.fUseLocation.setChecked(on);
        }
        dialogB.fLocationInfo.setText(on
                ? getString(R.string.location_set, vm.lat, vm.lng) : getString(R.string.location_off));
    }

    // ---------------------------------------------------------------------------------------------

    private static String text(EditText edit) {
        return edit.getText() == null ? "" : edit.getText().toString().trim();
    }

    private static BigDecimal decimal(EditText edit) {
        String t = text(edit).replace(',', '.');
        if (t.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(t);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Double valueOrNull(BigDecimal v) {
        return v == null ? null : v.doubleValue();
    }

    private static Integer integer(EditText edit) {
        String t = text(edit);
        if (t.isEmpty()) {
            return null;
        }
        try {
            return Integer.valueOf(t);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String trim(Double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    @Override
    public void onDestroyView() {
        handler.removeCallbacksAndMessages(null);
        header = null;
        dialogB = null;
        super.onDestroyView();
    }
}
