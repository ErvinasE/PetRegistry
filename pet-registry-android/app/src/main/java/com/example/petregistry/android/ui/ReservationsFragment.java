package com.example.petregistry.android.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.widget.LinearLayout;

import com.example.petregistry.android.R;
import com.example.petregistry.android.databinding.HeaderReservationsBinding;
import com.example.petregistry.android.model.Dto;
import com.example.petregistry.android.net.ApiCallback;
import com.example.petregistry.android.net.ApiError;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * "Rezervacijos" for the owner and for the caretaker. One screen, two roles: the SERVER decides what is in the
 * list (GET /api/reservations gives an owner only their own, a caretaker only the assigned ones).
 * Rows with unread chat messages are bold and have a red number (requirement 10).
 */
public class ReservationsFragment extends BaseListFragment {

    private HeaderReservationsBinding header;
    private Choice<Dto.ReservationStatus> statusChoice;
    private LocalDate dateFilter;
    private boolean caretaker;

    @Override
    protected String screenTitle() {
        return getString(R.string.reservations_title);
    }

    @Override
    protected int emptyTextRes() {
        return R.string.reservations_empty;
    }

    @Override
    protected void setupHeader(LinearLayout container) {
        caretaker = backend().session().role() == Dto.Role.CARETAKER;
        header = HeaderReservationsBinding.inflate(LayoutInflater.from(requireContext()), container, true);
        statusChoice = new Choice<Dto.ReservationStatus>(requireContext(), header.statusFilter)
                .set(Arrays.asList(Dto.ReservationStatus.values()), s -> Labels.status(requireContext(), s),
                        getString(R.string.any_status))
                .onChange(s -> reload());
        header.dateFilter.setOnClickListener(v -> Pickers.date(requireContext(),
                dateFilter == null ? LocalDate.now() : dateFilter, d -> {
                    dateFilter = d;
                    showDateFilter();
                    reload();
                }));
        header.dateClear.setOnClickListener(v -> {
            dateFilter = null;
            showDateFilter();
            reload();
        });
    }

    private void showDateFilter() {
        header.dateFilter.setText(dateFilter == null ? getString(R.string.res_filter_date) : Fmt.date(dateFilter));
        header.dateClear.setVisibility(dateFilter == null ? android.view.View.GONE : android.view.View.VISIBLE);
    }

    @Override
    protected void reload() {
        if (lb == null) {
            return;
        }
        startLoading();
        // first the unread numbers, then the reservations (one list needs both)
        backend().call(api().unread(), new ApiCallback<Dto.UnreadSummary>() {
            @Override
            public void onSuccess(Dto.UnreadSummary summary) {
                Map<Integer, Long> unread = new HashMap<>();
                if (summary != null) {
                    for (Dto.UnreadEntry e : summary.reservations) {
                        unread.put(e.reservationId, e.unread);
                    }
                }
                loadReservations(unread);
            }

            @Override
            public void onError(ApiError error) {
                if (alive()) {
                    loadReservations(new HashMap<>());
                }
            }
        });
    }

    private void loadReservations(Map<Integer, Long> unread) {
        Map<String, String> query = new LinkedHashMap<>();
        Dto.ReservationStatus status = statusChoice.value();
        if (status != null) {
            query.put("status", status.name());
        }
        if (dateFilter != null) {
            query.put("from", dateFilter.toString());
            query.put("to", dateFilter.toString());
        }
        load(api().reservations(query), list -> {
            Context c = requireContext();
            List<Dto.Reservation> sorted = new ArrayList<>(list);
            sorted.sort(Comparator.comparing((Dto.Reservation r) -> r.start).reversed());
            List<RowAdapter.Row> rows = new ArrayList<>();
            for (Dto.Reservation r : sorted) {
                String who;
                if (caretaker) {
                    who = r.petName + " · " + r.ownerName;
                } else {
                    who = r.petName + " · " + (r.caretakerName == null ? c.getString(R.string.no_caretaker_yet)
                            : r.caretakerName);
                }
                long count = unread.containsKey(r.id) ? unread.get(r.id) : 0;
                rows.add(new RowAdapter.Row(r, r.serviceTitle)
                        .subtitle(who)
                        .meta(Fmt.dateTime(r.start) + " · " + Fmt.money(c, r.price))
                        .badge(Labels.status(c, r.status), Labels.statusColor(c, r.status))
                        .unread(count));
            }
            showRows(rows);
            main().refreshUnread();
        }, error -> {
            stopLoading();
            showError(error);
        });
    }

    @Override
    protected void onRowClick(RowAdapter.Row row) {
        main().push(ReservationDetailFragment.create(((Dto.Reservation) row.tag).id));
    }

    @Override
    public void onDestroyView() {
        header = null;
        super.onDestroyView();
    }
}
