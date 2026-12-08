package com.example.petregistry.android.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.petregistry.android.model.Dto;
import com.example.petregistry.android.net.SessionStore;

import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;

/** The filters of the service search become the query of GET /api/services. */
public class SearchViewModelTest {

    @Test
    public void emptyFiltersSendOnlySorting() {
        SearchViewModel vm = new SearchViewModel();
        Map<String, String> q = vm.toQuery();
        assertEquals(2, q.size());
        assertEquals("title", q.get("sort"));
        assertEquals("asc", q.get("dir"));
        assertEquals(0, vm.activeFilters());
    }

    @Test
    public void setFiltersAreSent() {
        SearchViewModel vm = new SearchViewModel();
        vm.type = Dto.ServiceType.DOG_WALKING;
        vm.city = "  Vilnius ";
        vm.species = Dto.Species.DOG;
        vm.minPrice = new BigDecimal("10.50");
        vm.maxDuration = 90;
        vm.minRating = 4.0;
        vm.sort = "price";
        vm.ascending = false;
        Map<String, String> q = vm.toQuery();
        assertEquals("DOG_WALKING", q.get("type"));
        assertEquals("Vilnius", q.get("city"));
        assertEquals("DOG", q.get("species"));
        assertEquals("10.50", q.get("minPrice"));
        assertEquals("90", q.get("maxDuration"));
        assertEquals("4.0", q.get("minRating"));
        assertEquals("price", q.get("sort"));
        assertEquals("desc", q.get("dir"));
        // type, city, species, minPrice, maxDuration, minRating
        assertEquals(6, vm.activeFilters());
    }

    @Test
    public void timeIsSentOnlyTogetherWithADate() {
        SearchViewModel vm = new SearchViewModel();
        vm.time = LocalTime.of(10, 0);
        assertNull(vm.toQuery().get("time"));
        vm.date = LocalDate.of(2027, 3, 15);
        Map<String, String> q = vm.toQuery();
        assertEquals("2027-03-15", q.get("date"));
        assertEquals("10:00:00", q.get("time"));
    }

    @Test
    public void locationOnlyWhenSwitchedOnAndKnown() {
        SearchViewModel vm = new SearchViewModel();
        vm.lat = 54.68;
        vm.lng = 25.27;
        vm.maxDistanceKm = 5.0;
        assertFalse(vm.toQuery().containsKey("lat"));           // switch is off
        vm.useLocation = true;
        Map<String, String> q = vm.toQuery();
        assertEquals("54.68", q.get("lat"));
        assertEquals("25.27", q.get("lng"));
        assertEquals("5.0", q.get("maxDistanceKm"));
        assertTrue(vm.activeFilters() >= 1);
    }

    @Test
    public void clearFiltersKeepsTitleAndSort() {
        SearchViewModel vm = new SearchViewModel();
        vm.title = "šunų";
        vm.sort = "rating";
        vm.type = Dto.ServiceType.GROOMING;
        vm.useLocation = true;
        vm.lat = 1.0;
        vm.clearFilters();
        assertEquals(0, vm.activeFilters());
        assertEquals("šunų", vm.title);
        assertEquals("rating", vm.sort);
        assertFalse(vm.useLocation);
    }

    @Test
    public void serverAddressIsNormalized() {
        assertEquals("http://10.0.2.2:8080/", SessionStore.normalizeUrl("http://10.0.2.2:8080"));
        assertEquals("http://192.168.0.5:8080/", SessionStore.normalizeUrl("192.168.0.5:8080"));
        assertEquals("https://example.com/", SessionStore.normalizeUrl(" https://example.com/ "));
    }
}
