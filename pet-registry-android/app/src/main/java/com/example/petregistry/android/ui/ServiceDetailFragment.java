package com.example.petregistry.android.ui;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.petregistry.android.R;
import com.example.petregistry.android.databinding.FragmentServiceDetailBinding;
import com.example.petregistry.android.model.Dto;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * One service: price, text, who may use it, the caretakers who do it. A pet owner can open the provider's
 * public profile (reviews and comments) or start a booking.
 * Two calls run in parallel: GET /api/services/{id} and GET /api/services/{id}/caretakers.
 */
public class ServiceDetailFragment extends BaseFragment {

    private static final String ARG_ID = "id";

    private FragmentServiceDetailBinding b;
    private int serviceId;
    private Dto.CareService service;

    public static ServiceDetailFragment create(int serviceId) {
        ServiceDetailFragment f = new ServiceDetailFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_ID, serviceId);
        f.setArguments(args);
        return f;
    }

    @Override
    protected String screenTitle() {
        return getString(R.string.service_details);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        serviceId = requireArguments().getInt(ARG_ID);
        b = FragmentServiceDetailBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        boolean owner = backend().session().role() == Dto.Role.PET_OWNER;
        b.bookButton.setVisibility(View.GONE);
        b.companyButton.setVisibility(View.GONE);

        load(api().service(serviceId), s -> {
            service = s;
            show(s, owner);
        });
        load(api().serviceCaretakers(serviceId), this::showCaretakers);
    }

    private void show(Dto.CareService s, boolean owner) {
        Context c = requireContext();
        b.title.setText(s.title);
        b.priceLine.setText(c.getString(R.string.service_info_line, Fmt.money(c, s.price),
                Fmt.duration(c, s.durationMinutes), Fmt.rating(c, s.companyRating)));
        b.description.setText(s.description);

        String species = s.allowedSpecies == null ? "" : s.allowedSpecies.stream()
                .sorted().map(x -> Labels.species(c, x)).collect(Collectors.joining(", "));
        String sizes = s.allowedSizes == null ? "" : s.allowedSizes.stream()
                .sorted().map(x -> Labels.size(c, x)).collect(Collectors.joining(", "));
        StringBuilder details = new StringBuilder();
        details.append(c.getString(R.string.service_company, s.companyName + ", " + s.city)).append('\n');
        details.append(Labels.type(c, s.type)).append(" · ").append(Labels.location(c, s.location)).append('\n');
        details.append(c.getString(R.string.service_allowed, species)).append('\n');
        details.append(c.getString(R.string.service_sizes, sizes)).append('\n');
        details.append(Labels.serviceStatus(c, s.status));
        b.details.setText(details.toString());

        b.companyButton.setVisibility(View.VISIBLE);
        b.companyButton.setOnClickListener(v -> main().push(ProviderProfileFragment.forCompany(s.companyId, s.companyName)));

        if (owner) {
            b.bookButton.setVisibility(View.VISIBLE);
            boolean bookable = s.status == Dto.ServiceStatus.ACTIVE;
            b.bookButton.setEnabled(bookable);
            b.bookButton.setText(bookable ? getString(R.string.service_book) : getString(R.string.service_unavailable));
            b.bookButton.setOnClickListener(v -> main().push(BookFragment.forService(serviceId)));
        }
    }

    private void showCaretakers(List<Dto.Caretaker> caretakers) {
        Context c = requireContext();
        List<RowAdapter.Row> rows = new ArrayList<>();
        for (Dto.Caretaker t : caretakers) {
            int years = t.experienceYears == null ? 0 : t.experienceYears;
            rows.add(new RowAdapter.Row(t, t.fullName())
                    .subtitle(t.bio)
                    .meta(c.getString(R.string.caretaker_row_meta, Fmt.rating(c, t.averageRating), years)));
        }
        b.noCaretakers.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        RowViews.fill(b.caretakers, rows, row -> {
            Dto.Caretaker t = (Dto.Caretaker) row.tag;
            main().push(ProviderProfileFragment.forCaretaker(t.id, t.fullName()));
        }, null);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
