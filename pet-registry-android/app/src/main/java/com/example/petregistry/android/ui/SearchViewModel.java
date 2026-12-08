package com.example.petregistry.android.ui;

import androidx.lifecycle.ViewModel;

import com.example.petregistry.android.model.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The search filters of the service list.
 * <p>
 * A ViewModel is a small object that Android keeps alive while the phone is rotated. The Activity and the
 * Fragments are destroyed and created again on rotation, so fields inside a Fragment would be lost;
 * a ViewModel keeps them. (Like state that lives above a component in React.)
 * toQuery() turns the filters into the ?name=value pairs of GET /api/services (only the set ones).
 */
public class SearchViewModel extends ViewModel {

    public String title = "";
    public Dto.ServiceType type;
    public String city = "";
    public Dto.Species species;
    public Dto.PetSize size;
    public BigDecimal minPrice;
    public BigDecimal maxPrice;
    public Integer minDuration;
    public Integer maxDuration;
    public Dto.ServiceLocation location;
    public Double minRating;
    public LocalDate date;
    public LocalTime time;

    /** Distance search: the position of the device (set when the user switches it on) and the radius. */
    public boolean useLocation;
    public Double lat;
    public Double lng;
    public Double maxDistanceKm;

    /** One of: title, price, distance, rating, popularity. */
    public String sort = "title";
    public boolean ascending = true;

    public Map<String, String> toQuery() {
        Map<String, String> q = new LinkedHashMap<>();
        put(q, "title", title);
        put(q, "type", type == null ? null : type.name());
        put(q, "city", city);
        put(q, "species", species == null ? null : species.name());
        put(q, "size", size == null ? null : size.name());
        put(q, "minPrice", minPrice == null ? null : minPrice.toPlainString());
        put(q, "maxPrice", maxPrice == null ? null : maxPrice.toPlainString());
        put(q, "minDuration", minDuration == null ? null : String.valueOf(minDuration));
        put(q, "maxDuration", maxDuration == null ? null : String.valueOf(maxDuration));
        put(q, "location", location == null ? null : location.name());
        put(q, "minRating", minRating == null ? null : String.valueOf(minRating));
        put(q, "date", date == null ? null : date.toString());
        put(q, "time", date == null || time == null ? null : DateTimeFormatter.ISO_LOCAL_TIME.format(time));
        boolean hasPosition = useLocation && lat != null && lng != null;
        if (hasPosition) {
            put(q, "lat", String.valueOf(lat));
            put(q, "lng", String.valueOf(lng));
            put(q, "maxDistanceKm", maxDistanceKm == null ? null : String.valueOf(maxDistanceKm));
        }
        // The server refuses "sort by distance" without a position, so do not ask for it until we have one
        put(q, "sort", "distance".equals(sort) && !hasPosition ? null : sort);
        put(q, "dir", ascending ? "asc" : "desc");
        return q;
    }

    private static void put(Map<String, String> q, String key, String value) {
        if (value != null && !value.trim().isEmpty()) {
            q.put(key, value.trim());
        }
    }

    /** How many filters (not counting the title and the sorting) are on: shown on the "Filtrai" button. */
    public int activeFilters() {
        int n = 0;
        n += type != null ? 1 : 0;
        n += city != null && !city.trim().isEmpty() ? 1 : 0;
        n += species != null ? 1 : 0;
        n += size != null ? 1 : 0;
        n += minPrice != null ? 1 : 0;
        n += maxPrice != null ? 1 : 0;
        n += minDuration != null ? 1 : 0;
        n += maxDuration != null ? 1 : 0;
        n += location != null ? 1 : 0;
        n += minRating != null ? 1 : 0;
        n += date != null ? 1 : 0;
        n += useLocation && lat != null ? 1 : 0;
        return n;
    }

    public void clearFilters() {
        type = null;
        city = "";
        species = null;
        size = null;
        minPrice = null;
        maxPrice = null;
        minDuration = null;
        maxDuration = null;
        location = null;
        minRating = null;
        date = null;
        time = null;
        useLocation = false;
        lat = null;
        lng = null;
        maxDistanceKm = null;
    }
}
