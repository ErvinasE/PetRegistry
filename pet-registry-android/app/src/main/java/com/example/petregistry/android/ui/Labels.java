package com.example.petregistry.android.ui;

import android.content.Context;

import com.example.petregistry.android.R;
import com.example.petregistry.android.model.Dto;

/**
 * The Lithuanian text of every enum value. The text is in strings.xml (not in the code), so a translation
 * only needs a new values-xx/strings.xml. The switch is the only place that knows which string belongs to which value.
 */
public final class Labels {

    private Labels() {
    }

    public static String status(Context c, Dto.ReservationStatus s) {
        if (s == null) {
            return "";
        }
        switch (s) {
            case PENDING:
                return c.getString(R.string.status_pending);
            case CONFIRMED:
                return c.getString(R.string.status_confirmed);
            case IN_PROGRESS:
                return c.getString(R.string.status_in_progress);
            case COMPLETED:
                return c.getString(R.string.status_completed);
            case CANCELLED:
                return c.getString(R.string.status_cancelled);
            default:
                return c.getString(R.string.status_rejected);
        }
    }

    /** The colour of the status chip. */
    public static int statusColor(Context c, Dto.ReservationStatus s) {
        int res;
        if (s == null) {
            res = R.color.status_cancelled;
        } else {
            switch (s) {
                case PENDING:
                    res = R.color.status_pending;
                    break;
                case CONFIRMED:
                    res = R.color.status_confirmed;
                    break;
                case IN_PROGRESS:
                    res = R.color.status_in_progress;
                    break;
                case COMPLETED:
                    res = R.color.status_completed;
                    break;
                case REJECTED:
                    res = R.color.status_rejected;
                    break;
                default:
                    res = R.color.status_cancelled;
            }
        }
        return c.getColor(res);
    }

    public static String type(Context c, Dto.ServiceType t) {
        if (t == null) {
            return "";
        }
        switch (t) {
            case VETERINARY:
                return c.getString(R.string.type_veterinary);
            case GROOMING:
                return c.getString(R.string.type_grooming);
            case PET_SITTING:
                return c.getString(R.string.type_pet_sitting);
            case DOG_WALKING:
                return c.getString(R.string.type_dog_walking);
            default:
                return c.getString(R.string.type_boarding);
        }
    }

    public static String species(Context c, Dto.Species s) {
        if (s == null) {
            return "";
        }
        switch (s) {
            case DOG:
                return c.getString(R.string.species_dog);
            case CAT:
                return c.getString(R.string.species_cat);
            case BIRD:
                return c.getString(R.string.species_bird);
            case RODENT:
                return c.getString(R.string.species_rodent);
            default:
                return c.getString(R.string.species_other);
        }
    }

    public static String size(Context c, Dto.PetSize s) {
        if (s == null) {
            return "";
        }
        switch (s) {
            case SMALL:
                return c.getString(R.string.size_small);
            case MEDIUM:
                return c.getString(R.string.size_medium);
            default:
                return c.getString(R.string.size_large);
        }
    }

    public static String location(Context c, Dto.ServiceLocation l) {
        if (l == null) {
            return "";
        }
        switch (l) {
            case PROVIDER_PREMISES:
                return c.getString(R.string.location_provider_premises);
            case CLIENT_HOME:
                return c.getString(R.string.location_client_home);
            default:
                return c.getString(R.string.location_outdoors);
        }
    }

    public static String serviceStatus(Context c, Dto.ServiceStatus s) {
        if (s == null) {
            return "";
        }
        switch (s) {
            case ACTIVE:
                return c.getString(R.string.service_status_active);
            case TEMPORARILY_UNAVAILABLE:
                return c.getString(R.string.service_status_temporarily_unavailable);
            default:
                return c.getString(R.string.service_status_inactive);
        }
    }

    public static String role(Context c, Dto.Role r) {
        if (r == null) {
            return "";
        }
        switch (r) {
            case ADMIN:
                return c.getString(R.string.role_admin);
            case COMPANY_MANAGER:
                return c.getString(R.string.role_company_manager);
            case CARETAKER:
                return c.getString(R.string.role_caretaker);
            default:
                return c.getString(R.string.role_pet_owner);
        }
    }

    public static String timeOffKind(Context c, Dto.TimeOffKind k) {
        if (k == null) {
            return "";
        }
        return k == Dto.TimeOffKind.VACATION ? c.getString(R.string.timeoff_vacation)
                : c.getString(R.string.timeoff_unavailable);
    }

    /** 1 = Monday ... 7 = Sunday; null = every day. */
    public static String day(Context c, Integer dayOfWeek) {
        if (dayOfWeek == null) {
            return c.getString(R.string.every_day);
        }
        int[] ids = {R.string.day_1, R.string.day_2, R.string.day_3, R.string.day_4, R.string.day_5,
                R.string.day_6, R.string.day_7};
        int index = dayOfWeek - 1;
        return index >= 0 && index < ids.length ? c.getString(ids[index]) : "";
    }
}
