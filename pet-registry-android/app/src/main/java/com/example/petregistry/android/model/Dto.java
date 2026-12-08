package com.example.petregistry.android.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * All the JSON shapes of the REST API in one place.
 * <p>
 * A "DTO" (data transfer object) is a class that only carries data between the server and the app.
 * It is like a TypeScript interface for JSON. Gson fills the public fields by name, so the field names
 * here must be the same as the JSON names of the server (see the Java records in pet-registry-api/.../dto).
 */
public final class Dto {

    private Dto() {
    }

    // ---------- enums (same names as the server; Gson reads and writes them as text) ----------

    public enum Role { ADMIN, COMPANY_MANAGER, CARETAKER, PET_OWNER }

    public enum ReservationStatus { PENDING, CONFIRMED, IN_PROGRESS, COMPLETED, CANCELLED, REJECTED }

    public enum ServiceType { VETERINARY, GROOMING, PET_SITTING, DOG_WALKING, BOARDING }

    public enum Species { DOG, CAT, BIRD, RODENT, OTHER }

    public enum PetSize { SMALL, MEDIUM, LARGE }

    public enum ServiceLocation { PROVIDER_PREMISES, CLIENT_HOME, OUTDOORS }

    public enum ServiceStatus { ACTIVE, TEMPORARILY_UNAVAILABLE, INACTIVE }

    public enum TimeOffKind { VACATION, UNAVAILABLE }

    // ---------- login, register, profile ----------

    public static class LoginRequest {
        public String username;
        public String password;

        public LoginRequest(String username, String password) {
            this.username = username;
            this.password = password;
        }
    }

    public static class LoginResponse {
        public Integer id;
        public Role role;
        public String fullName;
        public Integer companyId;
        public String token;
        public long expiresInHours;
    }

    /** Used for register (POST /api/auth/register) and for changing the own owner profile (PUT /api/owners/{id}). */
    public static class OwnerRequest {
        public String username;
        public String password;
        public String email;
        public String firstName;
        public String lastName;
        public String phone;
        public String address;
    }

    public static class OwnerResponse {
        public Integer id;
        public String username;
        public String email;
        public String firstName;
        public String lastName;
        public String phone;
        public String address;
        public boolean blocked;
        public LocalDateTime createdAt;
        public double averageRating;
    }

    public static class CaretakerRequest {
        public String username;
        public String password;
        public String email;
        public String firstName;
        public String lastName;
        public String phone;
        public String bio;
        public Integer experienceYears;
        public Integer companyId;
    }

    /** The answer of GET /api/auth/me: any user, the fields of other roles are null. */
    public static class UserResponse {
        public Integer id;
        public Role role;
        public String username;
        public String email;
        public String firstName;
        public String lastName;
        public String phone;
        public boolean blocked;
        public LocalDateTime createdAt;
        public String address;
        public String bio;
        public Integer experienceYears;
        public Integer companyId;
        public String companyName;
        public double averageRating;
    }

    // ---------- pets ----------

    public static class Pet {
        public Integer id;
        public Integer ownerId;
        public String ownerName;
        public String name;
        public Species species;
        public PetSize size;
        public LocalDate birthDate;
        public BigDecimal weightKg;
        public String notes;
        public String photoPath;
    }

    public static class PetRequest {
        public String name;
        public Species species;
        public PetSize size;
        public LocalDate birthDate;
        public BigDecimal weightKg;
        public String notes;
    }

    // ---------- services, caretakers, companies ----------

    public static class CareService {
        public Integer id;
        public String title;
        public String description;
        public ServiceType type;
        public BigDecimal price;
        public int durationMinutes;
        public ServiceLocation location;
        public Integer companyId;
        public String companyName;
        public String city;
        public Set<Species> allowedSpecies;
        public Set<PetSize> allowedSizes;
        public ServiceStatus status;
        public double companyRating;
        public long popularity;
        public Double distanceKm;
    }

    public static class Caretaker {
        public Integer id;
        public String username;     // only for the person himself, his manager and the admin (else null)
        public String email;        // same
        public String firstName;
        public String lastName;
        public String phone;        // same
        public String bio;
        public Integer experienceYears;
        public Integer companyId;
        public String companyName;
        public boolean blocked;
        public LocalDateTime createdAt;
        public double averageRating;
        public int maxConcurrentAnimals;

        public String fullName() {
            return firstName + " " + lastName;
        }
    }

    public static class Company {
        public Integer id;
        public String name;
        public String companyCode;
        public String city;
        public String address;
        public boolean active;
        public int servicesCount;
        public int caretakersCount;
        public double averageRating;
        public double providerRating;   // with the caretakers' reviews: the same number as in the search
    }

    // ---------- reservations and reviews ----------

    public static class ReservationRequest {
        public Integer petId;
        public Integer serviceId;
        public Integer caretakerId;     // optional
        public LocalDateTime start;
    }

    public static class Reservation {
        public Integer id;
        public ReservationStatus status;
        public LocalDateTime start;
        public LocalDateTime end;
        public BigDecimal price;
        public Integer ownerId;
        public String ownerName;
        public Integer petId;
        public String petName;
        public Integer serviceId;
        public String serviceTitle;
        public Integer companyId;
        public Integer caretakerId;
        public String caretakerName;
        public LocalDateTime createdAt;
    }

    public static class ReviewTarget {
        public Integer userId;
        public Integer companyId;
        public String name;
    }

    public static class ReviewRequest {
        public Integer targetUserId;
        public Integer targetCompanyId;
        public Integer rating;
        public Integer petBehaviorRating;
        public String comment;
    }

    public static class Review {
        public Integer id;
        public Integer reservationId;
        public Integer authorId;
        public String authorName;
        public Integer targetUserId;
        public Integer targetCompanyId;
        public String targetName;
        public int rating;
        public Integer petBehaviorRating;
        public String comment;
        public boolean active;
        public LocalDateTime createdAt;
    }

    // ---------- calendar ----------

    public static class WorkHoursItem {
        public Integer dayOfWeek;       // 1 = Monday ... 7 = Sunday
        public LocalTime startTime;
        public LocalTime endTime;

        public WorkHoursItem(Integer dayOfWeek, LocalTime startTime, LocalTime endTime) {
            this.dayOfWeek = dayOfWeek;
            this.startTime = startTime;
            this.endTime = endTime;
        }
    }

    public static class BreakItem {
        public Integer dayOfWeek;       // null = every day
        public LocalTime startTime;
        public LocalTime endTime;

        public BreakItem(Integer dayOfWeek, LocalTime startTime, LocalTime endTime) {
            this.dayOfWeek = dayOfWeek;
            this.startTime = startTime;
            this.endTime = endTime;
        }
    }

    public static class WorkHoursRequest {
        public List<WorkHoursItem> items = new ArrayList<>();
    }

    public static class BreaksRequest {
        public List<BreakItem> items = new ArrayList<>();
    }

    public static class TimeOffRequest {
        public LocalDateTime from;
        public LocalDateTime to;
        public TimeOffKind kind;
        public String note;
    }

    public static class TimeOff {
        public Integer id;
        public Integer caretakerId;
        public Integer companyId;
        public LocalDateTime from;
        public LocalDateTime to;
        public TimeOffKind kind;
        public String note;
    }

    public static class Calendar {
        public Integer caretakerId;
        public int maxConcurrentAnimals;
        public boolean usesDefaultHours;
        public List<WorkHoursItem> workHours = new ArrayList<>();
        public List<BreakItem> breaks = new ArrayList<>();
        public List<TimeOff> timeOff = new ArrayList<>();
    }

    public static class FreeSlot {
        public LocalDateTime start;
        public LocalDateTime end;
        public List<Integer> caretakerIds;
    }

    public static class DayReservation {
        public Integer id;
        public LocalDateTime start;
        public LocalDateTime end;
        public ReservationStatus status;
        public String petName;
        public String serviceTitle;
    }

    public static class Day {
        public LocalDate date;
        public Integer caretakerId;
        public int maxConcurrentAnimals;
        public List<WorkHoursItem> workIntervals = new ArrayList<>();
        public List<BreakItem> breaks = new ArrayList<>();
        public List<TimeOff> timeOff = new ArrayList<>();
        public List<DayReservation> reservations = new ArrayList<>();
    }

    // ---------- messages ----------

    public static class MessageRequest {
        public String body;
        public Integer recipientId;

        public MessageRequest(String body, Integer recipientId) {
            this.body = body;
            this.recipientId = recipientId;
        }
    }

    public static class EditBodyRequest {
        public String body;

        public EditBodyRequest(String body) {
            this.body = body;
        }
    }

    public static class Message {
        public Integer id;
        public Integer reservationId;
        public Integer senderId;
        public String senderName;
        public Role senderRole;
        public Integer recipientId;
        public String recipientName;
        public String body;
        public LocalDateTime sentAt;
        public LocalDateTime readAt;
        public LocalDateTime editedAt;
        public boolean edited;
        public boolean mine;
        public boolean unread;
    }

    public static class UnreadEntry {
        public Integer reservationId;
        public long unread;
    }

    public static class UnreadSummary {
        public long total;
        public List<UnreadEntry> reservations = new ArrayList<>();
    }

    public static class Participant {
        public Integer id;
        public String name;
        public Role role;
    }

    // ---------- doing the service ----------

    public static class ReportRequest {
        public String actionsDescription;
        public Boolean fed;
        public BigDecimal walkDistanceKm;
    }

    public static class Photo {
        public Integer id;
        public Integer reservationId;
        public String url;
        public String originalName;
        public Integer uploadedBy;
        public LocalDateTime uploadedAt;
    }

    public static class IncidentRequest {
        public String description;

        public IncidentRequest(String description) {
            this.description = description;
        }
    }

    public static class Incident {
        public Integer id;
        public Integer reservationId;
        public Integer reportedById;
        public String reportedByName;
        public String description;
        public LocalDateTime createdAt;
    }

    public static class Report {
        public Integer reservationId;
        public ReservationStatus status;
        public LocalDateTime actualStart;
        public LocalDateTime actualEnd;
        public String actionsDescription;
        public Boolean fed;
        public BigDecimal walkDistanceKm;
        public List<Photo> photos = new ArrayList<>();
        public List<Incident> incidents = new ArrayList<>();
    }

    // ---------- public comments ----------

    public static class CommentRequest {
        public String body;
        public Integer parentId;

        public CommentRequest(String body, Integer parentId) {
            this.body = body;
            this.parentId = parentId;
        }
    }

    public static class Comment {
        public Integer id;
        public Integer caretakerId;
        public Integer companyId;
        public Integer authorId;
        public String authorName;
        public Role authorRole;
        public Integer parentId;
        public String body;
        public LocalDateTime createdAt;
        public LocalDateTime editedAt;
        public boolean edited;
        public boolean removed;
        public boolean mine;
        public List<Comment> replies = new ArrayList<>();
    }
}
