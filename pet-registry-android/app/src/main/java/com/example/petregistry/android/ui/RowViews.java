package com.example.petregistry.android.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;

import com.example.petregistry.android.databinding.ItemRowBinding;

import java.util.List;
import java.util.function.Consumer;

/**
 * Fills a LinearLayout with rows. For SHORT lists inside a scrolling detail screen (a few caretakers, reviews,
 * incidents): a RecyclerView inside a ScrollView is awkward, so we add the row views by hand.
 */
public final class RowViews {

    private RowViews() {
    }

    public static void fill(LinearLayout container, List<RowAdapter.Row> rows, Consumer<RowAdapter.Row> onClick,
                            Consumer<RowAdapter.Row> onLongClick) {
        container.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(container.getContext());
        for (RowAdapter.Row row : rows) {
            ItemRowBinding v = ItemRowBinding.inflate(inflater, container, false);
            RowAdapter.bind(v, row);
            if (onClick != null) {
                v.getRoot().setOnClickListener(x -> onClick.accept(row));
            }
            if (onLongClick != null) {
                v.getRoot().setOnLongClickListener(x -> {
                    onLongClick.accept(row);
                    return true;
                });
            }
            container.addView(v.getRoot());
        }
        container.setVisibility(rows.isEmpty() ? View.GONE : View.VISIBLE);
    }
}
