package com.example.petregistry.android.ui;

import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.petregistry.android.databinding.ItemRowBinding;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * One adapter for all the simple lists (pets, services, reservations, reviews ...).
 * <p>
 * A RecyclerView shows a long list with a few row views that are reused while you scroll (like a virtualized
 * list in React or a ListView in other toolkits). The adapter tells it how many rows there are and how to
 * fill one row. A screen turns its objects into Row objects (title, subtitle ...); "tag" keeps the original
 * object, so a click can give it back.
 */
public class RowAdapter extends RecyclerView.Adapter<RowAdapter.Holder> {

    /** What one row shows. */
    public static class Row {
        public Object tag;
        public String title;
        public String subtitle;
        public String meta;
        public String badge;
        public int badgeColor;
        public long unread;         // > 0: the title is bold and a red number is shown (requirement 10)

        public Row(Object tag, String title) {
            this.tag = tag;
            this.title = title;
        }

        public Row subtitle(String value) {
            this.subtitle = value;
            return this;
        }

        public Row meta(String value) {
            this.meta = value;
            return this;
        }

        public Row badge(String text, int color) {
            this.badge = text;
            this.badgeColor = color;
            return this;
        }

        public Row unread(long count) {
            this.unread = count;
            return this;
        }
    }

    private final List<Row> rows = new ArrayList<>();
    private final Consumer<Row> onClick;
    private Consumer<Row> onLongClick;

    public RowAdapter(Consumer<Row> onClick) {
        this.onClick = onClick;
    }

    public RowAdapter onLongClick(Consumer<Row> handler) {
        this.onLongClick = handler;
        return this;
    }

    /** The original object of a row (used by the UI tests to find a row by id). */
    public Object tagAt(int position) {
        return position >= 0 && position < rows.size() ? rows.get(position).tag : null;
    }

    public void submit(List<Row> newRows) {
        rows.clear();
        rows.addAll(newRows);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemRowBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Row row = rows.get(position);
        ItemRowBinding v = holder.b;
        bind(v, row);
        v.getRoot().setOnClickListener(x -> onClick.accept(row));
        if (onLongClick != null) {
            v.getRoot().setOnLongClickListener(x -> {
                onLongClick.accept(row);
                return true;
            });
        } else {
            v.getRoot().setOnLongClickListener(null);
            v.getRoot().setLongClickable(false);
        }
    }

    /** Fills one row view. Also used by RowViews for short lists that are not in a RecyclerView. */
    static void bind(ItemRowBinding v, Row row) {
        v.title.setText(row.title);
        v.title.setTypeface(null, row.unread > 0 ? Typeface.BOLD : Typeface.NORMAL);
        setText(v.subtitle, row.subtitle);
        setText(v.meta, row.meta);
        if (row.badge == null) {
            v.badge.setVisibility(View.GONE);
        } else {
            v.badge.setVisibility(View.VISIBLE);
            v.badge.setText(row.badge);
            v.badge.getBackground().mutate().setTint(row.badgeColor);
        }
        if (row.unread > 0) {
            v.unread.setVisibility(View.VISIBLE);
            v.unread.setText(String.valueOf(row.unread));
        } else {
            v.unread.setVisibility(View.GONE);
        }
    }

    private static void setText(android.widget.TextView view, String text) {
        if (text == null || text.isEmpty()) {
            view.setVisibility(View.GONE);
        } else {
            view.setVisibility(View.VISIBLE);
            view.setText(text);
        }
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemRowBinding b;

        Holder(ItemRowBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }
}
