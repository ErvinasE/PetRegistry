package com.example.petregistry.android;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.example.petregistry.android.databinding.ActivityMainBinding;
import com.example.petregistry.android.model.Dto;
import com.example.petregistry.android.net.ApiCallback;
import com.example.petregistry.android.net.ApiError;
import com.example.petregistry.android.net.Backend;
import com.example.petregistry.android.ui.CalendarFragment;
import com.example.petregistry.android.ui.LoginFragment;
import com.example.petregistry.android.ui.PetsFragment;
import com.example.petregistry.android.ui.ProfileFragment;
import com.example.petregistry.android.ui.ReservationsFragment;
import com.example.petregistry.android.ui.ServicesFragment;
import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.snackbar.Snackbar;

/**
 * The only Activity (one screen of the Android system). Every screen of the app is a Fragment (a piece of
 * UI that lives inside an Activity) that this class puts into the container.
 * <p>
 * Compare with the JavaFX desktop app: MainActivity is the main window with a tab bar, and each Fragment
 * is the content of one tab (an FXML + its controller). The tabs depend on the role of the user.
 */
public class MainActivity extends AppCompatActivity implements Backend.SessionListener {

    private ActivityMainBinding b;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        b = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        // Edge-to-edge: the app draws under the status bar and the navigation bar, so we move the toolbar
        // down by the status bar height and lift the content by the navigation bar / keyboard height.
        ViewCompat.setOnApplyWindowInsetsListener(b.main, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            b.toolbar.setPadding(0, bars.top, 0, 0);
            v.setPadding(bars.left, 0, bars.right, Math.max(bars.bottom, ime.bottom));
            return insets;
        });

        b.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        getSupportFragmentManager().addOnBackStackChangedListener(this::updateBackArrow);

        Backend.get().setSessionListener(this);

        if (Backend.get().session().isLoggedIn()) {
            configureTabs(savedInstanceState == null);
        } else if (savedInstanceState == null) {
            showLogin();
        }
        updateBackArrow();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Backend.get().setSessionListener(this);
        refreshUnread();
    }

    // ---------------------------------------------------------------------------------------------
    // navigation
    // ---------------------------------------------------------------------------------------------

    /** Login screen: no tabs, no back arrow. */
    public void showLogin() {
        clearBackStack();
        b.bottomNav.setVisibility(View.GONE);
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.container, new LoginFragment())
                .commit();
        updateBackArrow();
    }

    /** After a good login: show the tabs of the user's role. */
    public void showHome() {
        configureTabs(true);
    }

    private void configureTabs(boolean selectFirst) {
        Dto.Role role = Backend.get().session().role();
        b.bottomNav.getMenu().clear();
        b.bottomNav.inflateMenu(role == Dto.Role.CARETAKER ? R.menu.menu_bottom_caretaker : R.menu.menu_bottom_owner);
        b.bottomNav.setVisibility(View.VISIBLE);
        b.bottomNav.setOnItemSelectedListener(item -> {
            selectTab(item.getItemId());
            return true;
        });
        b.bottomNav.setOnItemReselectedListener(item -> selectTab(item.getItemId()));
        if (selectFirst) {
            int first = role == Dto.Role.CARETAKER ? R.id.nav_reservations : R.id.nav_services;
            b.bottomNav.setSelectedItemId(first);
            selectTab(first);   // setSelectedItemId only calls the listener when the item changes
        }
        refreshUnread();
    }

    private void selectTab(int id) {
        Fragment fragment;
        if (id == R.id.nav_services) {
            fragment = new ServicesFragment();
        } else if (id == R.id.nav_reservations) {
            fragment = new ReservationsFragment();
        } else if (id == R.id.nav_pets) {
            fragment = new PetsFragment();
        } else if (id == R.id.nav_calendar) {
            fragment = new CalendarFragment();
        } else {
            fragment = new ProfileFragment();
        }
        clearBackStack();
        hideKeyboard();
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.container, fragment)
                .commit();
    }

    /** Shows one of the bottom tabs (also when it is already the selected one: its back stack is cleared). */
    public void openTab(int id) {
        if (b.bottomNav.getSelectedItemId() == id) {
            selectTab(id);
        } else {
            b.bottomNav.setSelectedItemId(id);
        }
    }

    /** Opens a screen on top of the current one. The back arrow / back button returns. */
    public void push(Fragment fragment) {
        hideKeyboard();
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.container, fragment)
                .addToBackStack(null)
                .commit();
    }

    public void pop() {
        getSupportFragmentManager().popBackStack();
    }

    private void clearBackStack() {
        getSupportFragmentManager().popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
    }

    private void updateBackArrow() {
        boolean deep = getSupportFragmentManager().getBackStackEntryCount() > 0;
        if (deep) {
            b.toolbar.setNavigationIcon(R.drawable.ic_arrow_back);
            b.toolbar.setNavigationContentDescription(R.string.back);
        } else {
            b.toolbar.setNavigationIcon(null);
            b.toolbar.setNavigationContentDescription(null);
        }
    }

    public void setScreenTitle(String title) {
        b.toolbar.setTitle(title);
    }

    // ---------------------------------------------------------------------------------------------
    // session
    // ---------------------------------------------------------------------------------------------

    /** The server answered 401: the token is no longer good (it expired or the user was blocked). */
    @Override
    public void onSessionExpired() {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        showLogin();
        snack(getString(R.string.error_session_expired));
    }

    public void logout() {
        Backend.get().logout();
        showLogin();
    }

    // ---------------------------------------------------------------------------------------------
    // small helpers for the fragments
    // ---------------------------------------------------------------------------------------------

    public void snack(String message) {
        Snackbar bar = Snackbar.make(b.main, message, Snackbar.LENGTH_LONG);
        if (b.bottomNav.getVisibility() == View.VISIBLE) {
            bar.setAnchorView(b.bottomNav);
        }
        bar.show();
    }

    public void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
            }
        }
    }

    /** Asks the server how many messages the user has not read and puts the number on the Reservations tab. */
    public void refreshUnread() {
        if (!Backend.get().session().isLoggedIn()) {
            return;
        }
        Backend.get().call(Backend.get().api().unread(), new ApiCallback<Dto.UnreadSummary>() {
            @Override
            public void onSuccess(Dto.UnreadSummary result) {
                if (isFinishing() || isDestroyed() || b.bottomNav.getVisibility() != View.VISIBLE) {
                    return;
                }
                if (result != null && result.total > 0) {
                    BadgeDrawable badge = b.bottomNav.getOrCreateBadge(R.id.nav_reservations);
                    badge.setNumber((int) result.total);
                    badge.setVisible(true);
                } else {
                    b.bottomNav.removeBadge(R.id.nav_reservations);
                }
            }

            @Override
            public void onError(@NonNull ApiError error) {
                // a failed badge refresh is not worth a message
            }
        });
    }
}
