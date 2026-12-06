package com.example.petregistry.android.ui;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.function.Consumer;

/** The system date and time dialogs, with java.time values. (Android months start at 0, java.time months at 1.) */
public final class Pickers {

    private Pickers() {
    }

    public static void date(Context context, LocalDate initial, Consumer<LocalDate> onPicked) {
        LocalDate d = initial == null ? LocalDate.now() : initial;
        new DatePickerDialog(context, (view, year, month, day) -> onPicked.accept(LocalDate.of(year, month + 1, day)),
                d.getYear(), d.getMonthValue() - 1, d.getDayOfMonth()).show();
    }

    public static void time(Context context, LocalTime initial, Consumer<LocalTime> onPicked) {
        LocalTime t = initial == null ? LocalTime.of(9, 0) : initial;
        new TimePickerDialog(context, (view, hour, minute) -> onPicked.accept(LocalTime.of(hour, minute)),
                t.getHour(), t.getMinute(), true).show();
    }

    /** Date first, then time. */
    public static void dateTime(Context context, LocalDateTime initial, Consumer<LocalDateTime> onPicked) {
        LocalDateTime start = initial == null ? LocalDateTime.now().plusDays(1).withMinute(0).withSecond(0).withNano(0)
                : initial;
        date(context, start.toLocalDate(), date -> time(context, start.toLocalTime(),
                time -> onPicked.accept(LocalDateTime.of(date, time))));
    }
}
