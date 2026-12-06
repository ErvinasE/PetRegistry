package com.example.petregistry.android.ui;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;

import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;

import java.util.function.Consumer;

/**
 * Gets the position of the device once (for the distance search).
 * <p>
 * Android asks the user for the permission while the app runs (a "runtime permission"), because location is
 * private data: the user may say no, and may change the answer later in the system settings. The Fragment asks
 * (it owns the permission launcher); this helper only reads the position when the permission is there.
 * On the emulator the position is the one set in "Extended controls -> Location".
 */
public final class LocationHelper {

    private LocationHelper() {
    }

    public static String[] permissions() {
        return new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION};
    }

    public static boolean hasPermission(Context context) {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** Calls the consumer with the position, or with null when it cannot be found. Needs the permission first. */
    @SuppressLint("MissingPermission")
    public static void current(Context context, Consumer<Location> onResult) {
        if (!hasPermission(context)) {
            onResult.accept(null);
            return;
        }
        FusedLocationProviderClient client = LocationServices.getFusedLocationProviderClient(context);
        client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, new CancellationTokenSource().getToken())
                .addOnSuccessListener(location -> {
                    if (location != null) {
                        onResult.accept(location);
                    } else {
                        // no fresh fix: use the last known position
                        client.getLastLocation()
                                .addOnSuccessListener(onResult::accept)
                                .addOnFailureListener(e -> onResult.accept(null));
                    }
                })
                .addOnFailureListener(e -> onResult.accept(null));
    }
}
