package com.example.petregistry.android.ui;

import android.content.Context;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * A drop-down list (Material "exposed dropdown") that remembers the chosen VALUE, not only the text.
 * <p>
 * An AutoCompleteTextView only holds text. We keep a parallel list of the real values (enums, objects),
 * so the screen can ask choice.value() and get a Species or a Pet back.
 * With allowNone = true the first line is an empty choice ("Bet kuris") and value() is null for it.
 */
public class Choice<T> {

    private final AutoCompleteTextView view;
    private final List<T> values = new ArrayList<>();
    private int selected = -1;
    private Consumer<T> onChange;

    public Choice(Context context, AutoCompleteTextView view) {
        this.view = view;
        view.setOnItemClickListener((parent, v, position, id) -> {
            selected = position;
            if (onChange != null) {
                onChange.accept(value());
            }
        });
    }

    /** Sets the list. noneText = the text of the "no choice" line (its value is null), or null for no such line. */
    public Choice<T> set(List<T> items, Function<T, String> label, String noneText) {
        values.clear();
        List<String> labels = new ArrayList<>();
        if (noneText != null) {
            values.add(null);
            labels.add(noneText);
        }
        for (T item : items) {
            values.add(item);
            labels.add(label.apply(item));
        }
        view.setAdapter(new ArrayAdapter<>(view.getContext(), android.R.layout.simple_list_item_1, labels));
        // An AutoCompleteTextView filters its list by the text in the field. For a drop-down that is wrong: after
        // choosing "Katė" the list would show only "Katė" and "position" would be an index of the filtered list.
        // A huge threshold means "never enough letters to filter": the full list is always shown.
        view.setThreshold(Integer.MAX_VALUE);
        selected = -1;
        view.setText("", false);
        if (noneText != null) {
            select(0);
        }
        return this;
    }

    public Choice<T> onChange(Consumer<T> handler) {
        this.onChange = handler;
        return this;
    }

    /** The chosen value, or null when nothing (or the "none" line) is chosen. */
    public T value() {
        return selected >= 0 && selected < values.size() ? values.get(selected) : null;
    }

    public boolean hasSelection() {
        return selected >= 0;
    }

    public void select(int index) {
        if (index < 0 || index >= values.size()) {
            return;
        }
        selected = index;
        view.setText(view.getAdapter().getItem(index).toString(), false);
    }

    /** Selects the first value that matches (for example a pet with a given id). */
    public void selectWhere(java.util.function.Predicate<T> match) {
        for (int i = 0; i < values.size(); i++) {
            T v = values.get(i);
            if (v != null && match.test(v)) {
                select(i);
                return;
            }
        }
    }

    public void selectValue(T value) {
        int index = values.indexOf(value);
        if (index >= 0) {
            select(index);
        }
    }
}
