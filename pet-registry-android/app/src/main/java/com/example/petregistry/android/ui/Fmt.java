package com.example.petregistry.android.ui;

import android.content.Context;

import com.example.petregistry.android.R;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Small text formatters: dates, money, ratings. Lithuanian style: 2027-03-15 10:00. */
public final class Fmt {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private Fmt() {
    }

    public static String dateTime(LocalDateTime value) {
        return value == null ? "" : DATE_TIME.format(value);
    }

    public static String date(LocalDate value) {
        return value == null ? "" : DATE.format(value);
    }

    public static String time(LocalTime value) {
        return value == null ? "" : TIME.format(value);
    }

    public static String money(Context c, BigDecimal value) {
        if (value == null) {
            return "";
        }
        return c.getString(R.string.price_format, value.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString());
    }

    /** "4.5 ★", or "Dar nėra įvertinimų" when the average is 0 (the server sends 0 for "no reviews"). */
    public static String rating(Context c, double average) {
        if (average <= 0) {
            return c.getString(R.string.no_rating);
        }
        return String.format(Locale.US, "%.1f ★", average);
    }

    public static String stars(int rating) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= 5; i++) {
            sb.append(i <= rating ? '★' : '☆');
        }
        return sb.toString();
    }

    public static String duration(Context c, int minutes) {
        return c.getString(R.string.duration_format, minutes);
    }
}
