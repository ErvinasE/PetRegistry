package com.example.petregistry.android.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.petregistry.android.databinding.FragmentListBinding;

import java.util.List;

/**
 * A screen that is a list with pull-to-refresh, an empty text, an optional filter area and an optional + button.
 * The subclass says what to load (reload) and what a click does (onRowClick); this class does the rest.
 * The list is loaded again every time the screen comes back (onResume), so after you edit something
 * in a detail screen and press back, the list is fresh.
 */
public abstract class BaseListFragment extends BaseFragment {

    protected FragmentListBinding lb;
    protected RowAdapter adapter;

    @StringRes
    protected abstract int emptyTextRes();

    /** Load the data and call showRows(...). */
    protected abstract void reload();

    protected abstract void onRowClick(RowAdapter.Row row);

    /** Put filter views into the header, if the screen has filters. */
    protected void setupHeader(LinearLayout header) {
    }

    protected boolean hasFab() {
        return false;
    }

    protected void onFabClick() {
    }

    protected RowAdapter createAdapter() {
        return new RowAdapter(this::onRowClick);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        lb = FragmentListBinding.inflate(inflater, container, false);
        adapter = createAdapter();
        lb.list.setLayoutManager(new LinearLayoutManager(requireContext()));
        lb.list.setAdapter(adapter);
        lb.refresh.setOnRefreshListener(this::reload);
        lb.empty.setText(emptyTextRes());
        setupHeader(lb.header);
        if (lb.header.getChildCount() > 0) {
            lb.header.setVisibility(View.VISIBLE);
        }
        if (hasFab()) {
            lb.fab.setVisibility(View.VISIBLE);
            lb.fab.setOnClickListener(v -> onFabClick());
        }
        return lb.getRoot();
    }

    @Override
    public void onResume() {
        super.onResume();
        reload();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        lb = null;
    }

    protected void startLoading() {
        if (lb != null) {
            lb.refresh.setRefreshing(true);
        }
    }

    protected void showRows(List<RowAdapter.Row> rows) {
        if (lb == null) {
            return;
        }
        lb.refresh.setRefreshing(false);
        adapter.submit(rows);
        lb.empty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
    }

    protected void stopLoading() {
        if (lb != null) {
            lb.refresh.setRefreshing(false);
        }
    }
}
