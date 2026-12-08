package com.example.petregistry.android.ui;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.petregistry.android.R;
import com.example.petregistry.android.databinding.FragmentCalendarBinding;
import com.example.petregistry.android.databinding.ItemLineBinding;
import com.example.petregistry.android.databinding.ItemWorkDayBinding;
import com.example.petregistry.android.model.Dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The caretaker's calendar (requirement 8): work days and hours, breaks, how many animals at the same time,
 * vacations / days off, and a view of one day. The server uses all of it to compute the free times that owners
 * see when they book (GET /api/services/{id}/availability) and to refuse a booking that does not fit.
 * <p>
 * Work hours: one interval per weekday in this screen (08:00-20:00 is used when nothing is saved: the server
 * tells us with usesDefaultHours). The whole list is saved at once: PUT /api/caretakers/{id}/work-hours.
 */
public class CalendarFragment extends BaseFragment {

    private FragmentCalendarBinding b;
    private int caretakerId;
    private Dto.Calendar calendar;
    private int capacity = 1;

    // the state of the 7 weekday rows: Monday = index 0
    private final boolean[] working = new boolean[7];
    private final LocalTime[] starts = new LocalTime[7];
    private final LocalTime[] ends = new LocalTime[7];
    private final ItemWorkDayBinding[] rows = new ItemWorkDayBinding[7];
    private LocalDate dayShown;

    @Override
    protected String screenTitle() {
        return getString(R.string.cal_title);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        caretakerId = backend().session().userId();
        b = FragmentCalendarBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        buildWeekRows();
        b.saveHours.setOnClickListener(v -> saveHours());
        b.addBreak.setOnClickListener(v -> addBreak());
        b.capMinus.setOnClickListener(v -> setCapacityText(Math.max(1, capacity - 1)));
        b.capPlus.setOnClickListener(v -> setCapacityText(Math.min(20, capacity + 1)));
        b.capSave.setOnClickListener(v -> load(api().setCapacity(caretakerId, capacity), c -> {
            snack(R.string.saved);
            showCalendar(c);
        }));
        b.addTimeOff.setOnClickListener(v -> addTimeOff());
        b.dayButton.setOnClickListener(v -> Pickers.date(requireContext(),
                dayShown == null ? LocalDate.now() : dayShown, d -> {
                    dayShown = d;
                    loadDay();
                }));
    }

    @Override
    public void onResume() {
        super.onResume();
        loadCalendar();
        if (dayShown != null) {
            loadDay();
        }
    }

    // ---------------------------------------------------------------------------------------------
    // the week
    // ---------------------------------------------------------------------------------------------

    private void buildWeekRows() {
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        b.workDays.removeAllViews();
        for (int i = 0; i < 7; i++) {
            final int day = i;
            ItemWorkDayBinding row = ItemWorkDayBinding.inflate(inflater, b.workDays, false);
            row.dayCheck.setText(Labels.day(requireContext(), i + 1));
            row.dayCheck.setOnCheckedChangeListener((button, checked) -> {
                working[day] = checked;
                row.startBtn.setEnabled(checked);
                row.endBtn.setEnabled(checked);
            });
            row.startBtn.setOnClickListener(v -> Pickers.time(requireContext(), starts[day], t -> {
                starts[day] = t;
                showRow(day);
            }));
            row.endBtn.setOnClickListener(v -> Pickers.time(requireContext(), ends[day], t -> {
                ends[day] = t;
                showRow(day);
            }));
            rows[i] = row;
            b.workDays.addView(row.getRoot());
        }
    }

    private void showRow(int day) {
        ItemWorkDayBinding row = rows[day];
        row.dayCheck.setChecked(working[day]);
        row.startBtn.setText(Fmt.time(starts[day]));
        row.endBtn.setText(Fmt.time(ends[day]));
        row.startBtn.setEnabled(working[day]);
        row.endBtn.setEnabled(working[day]);
    }

    private void loadCalendar() {
        load(api().calendar(caretakerId), this::showCalendar);
    }

    private void showCalendar(Dto.Calendar c) {
        calendar = c;
        for (int i = 0; i < 7; i++) {
            working[i] = false;
            starts[i] = LocalTime.of(9, 0);
            ends[i] = LocalTime.of(18, 0);
        }
        if (c.usesDefaultHours) {
            // nothing saved yet: the server works with 08:00-20:00 every day
            for (int i = 0; i < 7; i++) {
                working[i] = true;
                starts[i] = LocalTime.of(8, 0);
                ends[i] = LocalTime.of(20, 0);
            }
        } else {
            boolean[] seen = new boolean[7];
            for (Dto.WorkHoursItem w : c.workHours) {
                int d = w.dayOfWeek - 1;
                if (d >= 0 && d < 7 && !seen[d]) {          // only the first interval of a day is shown
                    seen[d] = true;
                    working[d] = true;
                    starts[d] = w.startTime;
                    ends[d] = w.endTime;
                }
            }
        }
        b.defaultNote.setVisibility(c.usesDefaultHours ? View.VISIBLE : View.GONE);
        for (int i = 0; i < 7; i++) {
            showRow(i);
        }
        setCapacityText(Math.max(1, c.maxConcurrentAnimals));
        showBreaks(c.breaks);
        showTimeOff(c.timeOff);
    }

    private void saveHours() {
        Dto.WorkHoursRequest body = new Dto.WorkHoursRequest();
        for (int i = 0; i < 7; i++) {
            if (working[i]) {
                body.items.add(new Dto.WorkHoursItem(i + 1, starts[i], ends[i]));
            }
        }
        load(api().setWorkHours(caretakerId, body), c -> {
            snack(R.string.saved);
            showCalendar(c);
        });
    }

    // ---------------------------------------------------------------------------------------------
    // breaks
    // ---------------------------------------------------------------------------------------------

    private void showBreaks(List<Dto.BreakItem> breaks) {
        Context c = requireContext();
        b.breaks.removeAllViews();
        b.noBreaks.setVisibility(breaks.isEmpty() ? View.VISIBLE : View.GONE);
        LayoutInflater inflater = LayoutInflater.from(c);
        for (Dto.BreakItem item : breaks) {
            ItemLineBinding line = ItemLineBinding.inflate(inflater, b.breaks, false);
            line.text.setText(Labels.day(c, item.dayOfWeek) + ": " + Fmt.time(item.startTime) + " – " + Fmt.time(item.endTime));
            line.removeBtn.setOnClickListener(v -> {
                List<Dto.BreakItem> rest = new ArrayList<>(breaks);
                rest.remove(item);
                saveBreaks(rest);
            });
            b.breaks.addView(line.getRoot());
        }
    }

    private void saveBreaks(List<Dto.BreakItem> list) {
        Dto.BreaksRequest body = new Dto.BreaksRequest();
        body.items = list;
        load(api().setBreaks(caretakerId, body), c -> {
            snack(R.string.saved);
            showCalendar(c);
        });
    }

    /** Three small steps: which day, from when, until when. */
    private void addBreak() {
        Context c = requireContext();
        String[] days = new String[8];
        days[0] = getString(R.string.every_day);
        for (int i = 1; i <= 7; i++) {
            days[i] = Labels.day(c, i);
        }
        dialog().setTitle(R.string.cal_add_break)
                .setItems(days, (d, which) -> {
                    Integer dayOfWeek = which == 0 ? null : which;
                    Pickers.time(c, LocalTime.of(13, 0), from -> Pickers.time(c, from.plusHours(1), to -> {
                        List<Dto.BreakItem> all = new ArrayList<>(calendar.breaks);
                        all.add(new Dto.BreakItem(dayOfWeek, from, to));
                        saveBreaks(all);
                    }));
                })
                .show();
    }

    // ---------------------------------------------------------------------------------------------
    // capacity
    // ---------------------------------------------------------------------------------------------

    private void setCapacityText(int value) {
        capacity = value;
        b.capValue.setText(String.valueOf(value));
    }

    // ---------------------------------------------------------------------------------------------
    // vacations and days off
    // ---------------------------------------------------------------------------------------------

    private void showTimeOff(List<Dto.TimeOff> list) {
        Context c = requireContext();
        b.timeOff.removeAllViews();
        b.noTimeOff.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        LayoutInflater inflater = LayoutInflater.from(c);
        for (Dto.TimeOff t : list) {
            ItemLineBinding line = ItemLineBinding.inflate(inflater, b.timeOff, false);
            String note = t.note == null || t.note.isEmpty() ? "" : "\n" + t.note;
            line.text.setText(Labels.timeOffKind(c, t.kind) + ": " + Fmt.dateTime(t.from) + " – "
                    + Fmt.dateTime(t.to) + note);
            line.removeBtn.setOnClickListener(v -> confirmDelete(() ->
                    load(api().deleteTimeOff(t.id), x -> loadCalendar())));
            b.timeOff.addView(line.getRoot());
        }
    }

    /** Kind, then from, then until, then a note. */
    private void addTimeOff() {
        Context c = requireContext();
        String[] kinds = {Labels.timeOffKind(c, Dto.TimeOffKind.VACATION), Labels.timeOffKind(c, Dto.TimeOffKind.UNAVAILABLE)};
        dialog().setTitle(R.string.cal_add_time_off)
                .setItems(kinds, (d, which) -> {
                    Dto.TimeOffKind kind = which == 0 ? Dto.TimeOffKind.VACATION : Dto.TimeOffKind.UNAVAILABLE;
                    LocalDateTime start = LocalDate.now().plusDays(1).atTime(8, 0);
                    Pickers.dateTime(c, start, from -> Pickers.dateTime(c, from.plusDays(1), to ->
                            askNote(note -> {
                                Dto.TimeOffRequest body = new Dto.TimeOffRequest();
                                body.from = from;
                                body.to = to;
                                body.kind = kind;
                                body.note = note;
                                load(api().addTimeOff(caretakerId, body), created -> {
                                    snack(R.string.saved);
                                    loadCalendar();
                                });
                            })));
                })
                .show();
    }

    private void askNote(Consumer<String> done) {
        EditText input = new EditText(requireContext());
        input.setHint(R.string.cal_note_hint);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        FrameLayout box = new FrameLayout(requireContext());
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input);
        dialog().setTitle(R.string.cal_note)
                .setView(box)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, (d, w) -> done.accept(input.getText().toString().trim()))
                .show();
    }

    // ---------------------------------------------------------------------------------------------
    // one day
    // ---------------------------------------------------------------------------------------------

    private void loadDay() {
        b.dayButton.setText(Fmt.date(dayShown));
        load(api().calendarDay(caretakerId, dayShown.toString()), day -> {
            Context c = requireContext();
            StringBuilder sb = new StringBuilder();
            sb.append(c.getString(R.string.cal_day_hours)).append(' ');
            if (day.workIntervals.isEmpty()) {
                sb.append(c.getString(R.string.cal_day_off));
            } else {
                List<String> parts = new ArrayList<>();
                for (Dto.WorkHoursItem w : day.workIntervals) {
                    parts.add(Fmt.time(w.startTime) + "–" + Fmt.time(w.endTime));
                }
                sb.append(String.join(", ", parts));
            }
            sb.append('\n');
            if (!day.breaks.isEmpty()) {
                List<String> parts = new ArrayList<>();
                for (Dto.BreakItem br : day.breaks) {
                    parts.add(Fmt.time(br.startTime) + "–" + Fmt.time(br.endTime));
                }
                sb.append(c.getString(R.string.cal_day_breaks)).append(' ').append(String.join(", ", parts)).append('\n');
            }
            for (Dto.TimeOff t : day.timeOff) {
                sb.append(Labels.timeOffKind(c, t.kind)).append(": ").append(Fmt.dateTime(t.from)).append(" – ")
                        .append(Fmt.dateTime(t.to)).append('\n');
            }
            sb.append(c.getString(R.string.cal_day_bookings, day.reservations.size())).append('\n');
            for (Dto.DayReservation r : day.reservations) {
                sb.append("• ").append(Fmt.time(r.start.toLocalTime())).append("–").append(Fmt.time(r.end.toLocalTime()))
                        .append("  ").append(r.serviceTitle).append(" (").append(r.petName).append(", ")
                        .append(Labels.status(c, r.status)).append(")\n");
            }
            b.dayInfo.setText(sb.toString().trim());
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
