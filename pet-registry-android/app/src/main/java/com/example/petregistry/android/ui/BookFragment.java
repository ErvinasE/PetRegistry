package com.example.petregistry.android.ui;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.petregistry.android.R;
import com.example.petregistry.android.databinding.FragmentBookBinding;
import com.example.petregistry.android.model.Dto;
import com.google.android.material.chip.Chip;
import com.google.android.material.textfield.TextInputLayout;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Book a service, or change a PENDING reservation (owner).
 * <p>
 * The free times come from the server: GET /api/services/{id}/availability?date=...&caretakerId=...
 * (it knows work hours, breaks, vacations and how many animals a caretaker may have at once).
 * The server checks the same rules again in POST /api/reservations, so a time that was taken in the meantime
 * gives a 409 with a message, and the screen just shows it.
 */
public class BookFragment extends BaseFragment {

    private static final String ARG_SERVICE = "service";
    private static final String ARG_RESERVATION = "reservation";

    private FragmentBookBinding b;
    private int serviceId;
    private Integer reservationId;              // not null = change an existing reservation
    private Dto.CareService service;
    private Dto.Reservation editing;
    private Choice<Dto.Pet> petChoice;
    private Choice<Dto.Caretaker> caretakerChoice;
    private LocalDate date;
    private LocalDateTime selectedStart;
    private final Map<String, TextInputLayout> inputs = new LinkedHashMap<>();

    public static BookFragment forService(int serviceId) {
        BookFragment f = new BookFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_SERVICE, serviceId);
        f.setArguments(args);
        return f;
    }

    public static BookFragment forReservation(int reservationId, int serviceId) {
        BookFragment f = forService(serviceId);
        f.requireArguments().putInt(ARG_RESERVATION, reservationId);
        return f;
    }

    @Override
    protected String screenTitle() {
        return getString(reservationId == null ? R.string.book_title : R.string.book_edit_title);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        Bundle args = requireArguments();
        serviceId = args.getInt(ARG_SERVICE);
        reservationId = args.containsKey(ARG_RESERVATION) ? args.getInt(ARG_RESERVATION) : null;
        b = FragmentBookBinding.inflate(inflater, container, false);
        inputs.put("petId", b.petLayout);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        petChoice = new Choice<>(requireContext(), b.pet);
        caretakerChoice = new Choice<Dto.Caretaker>(requireContext(), b.caretaker).onChange(c -> {
            selectedStart = null;
            loadSlots();
        });
        b.bookButton.setText(reservationId == null ? R.string.book_button : R.string.save);
        b.bookButton.setOnClickListener(v -> submit());
        b.dateButton.setOnClickListener(v -> Pickers.date(requireContext(), date, d -> {
            date = d;
            selectedStart = null;
            showDate();
            loadSlots();
        }));

        // the date starts as tomorrow, so the free times are visible at once
        date = LocalDate.now().plusDays(1);
        showDate();

        load(api().service(serviceId), s -> {
            service = s;
            Context c = requireContext();
            b.summary.setText(c.getString(R.string.book_summary, s.title, Fmt.money(c, s.price),
                    Fmt.duration(c, s.durationMinutes)));
            loadPets();
            loadCaretakers();
        });
    }

    private void showDate() {
        b.dateButton.setText(date == null ? getString(R.string.book_pick_date) : Fmt.date(date));
    }

    /** Only the pets that this service accepts (species and size) are offered. */
    private void loadPets() {
        load(api().pets(), pets -> {
            List<Dto.Pet> fit = new ArrayList<>();
            for (Dto.Pet p : pets) {
                boolean speciesOk = service.allowedSpecies == null || service.allowedSpecies.contains(p.species);
                boolean sizeOk = service.allowedSizes == null || service.allowedSizes.contains(p.size);
                if (speciesOk && sizeOk) {
                    fit.add(p);
                }
            }
            petChoice.set(fit, p -> p.name + " (" + Labels.species(requireContext(), p.species) + ")", null);
            b.noPets.setVisibility(fit.isEmpty() ? View.VISIBLE : View.GONE);
            if (reservationId != null) {
                loadReservation();
            }
        });
    }

    private void loadCaretakers() {
        load(api().serviceCaretakers(serviceId), list -> {
            caretakerChoice.set(list, Dto.Caretaker::fullName, getString(R.string.any));
            if (editing != null && editing.caretakerId != null) {
                for (Dto.Caretaker t : list) {
                    if (t.id.equals(editing.caretakerId)) {
                        caretakerChoice.selectValue(t);
                    }
                }
            }
            loadSlots();
        });
    }

    private void loadReservation() {
        load(api().reservation(reservationId), r -> {
            editing = r;
            petChoice.selectWhere(p -> p.id.equals(r.petId));
            date = r.start.toLocalDate();
            selectedStart = r.start;
            showDate();
            loadCaretakers();
        });
    }

    private void loadSlots() {
        if (date == null || b == null) {
            return;
        }
        Dto.Caretaker caretaker = caretakerChoice.value();
        load(api().availability(serviceId, date.toString(), caretaker == null ? null : caretaker.id), slots -> {
            b.slots.removeAllViews();
            List<LocalDateTime> starts = new ArrayList<>();
            for (Dto.FreeSlot s : slots) {
                starts.add(s.start);
            }
            // when we change a reservation its own time counts as taken: still offer it
            if (editing != null && editing.start.toLocalDate().equals(date) && !starts.contains(editing.start)) {
                starts.add(editing.start);
                starts.sort(null);
            }
            for (LocalDateTime start : starts) {
                Chip chip = new Chip(requireContext());
                chip.setText(Fmt.time(start.toLocalTime()));
                chip.setCheckable(true);
                chip.setTag(start);
                chip.setContentDescription(Fmt.dateTime(start));
                chip.setChecked(start.equals(selectedStart));
                chip.setOnCheckedChangeListener((button, checked) -> {
                    if (checked) {
                        selectedStart = start;
                    }
                });
                b.slots.addView(chip);
            }
            b.noSlots.setVisibility(starts.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    private void submit() {
        Dto.Pet pet = petChoice.value();
        if (pet == null) {
            b.petLayout.setError(getString(R.string.book_pick_pet));
            return;
        }
        b.petLayout.setError(null);
        if (selectedStart == null) {
            snack(R.string.book_pick_slot);
            return;
        }
        Dto.Caretaker caretaker = caretakerChoice.value();
        Dto.ReservationRequest body = new Dto.ReservationRequest();
        body.petId = pet.id;
        body.serviceId = serviceId;
        body.caretakerId = caretaker == null ? null : caretaker.id;
        body.start = selectedStart;
        b.bookButton.setEnabled(false);
        retrofit2.Call<Dto.Reservation> call = reservationId == null
                ? api().book(body) : api().updateReservation(reservationId, body);
        load(call, r -> {
            if (reservationId == null) {
                snack(R.string.book_done);
                main().openTab(R.id.nav_reservations);
            } else {
                snack(R.string.book_changed);
                main().pop();
            }
        }, error -> {
            b.bookButton.setEnabled(true);
            showFieldErrors(error, inputs);
            if (error.status == 409) {
                loadSlots();        // the time may have been taken: show the fresh list
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
