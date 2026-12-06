package com.example.petregistry.repo;

import com.example.petregistry.db.JpaManager;
import com.example.petregistry.repo.jpa.JpaCalendarRepository;
import com.example.petregistry.repo.jpa.JpaCommentRepository;
import com.example.petregistry.repo.jpa.JpaCompanyRepository;
import com.example.petregistry.repo.jpa.JpaMessageRepository;
import com.example.petregistry.repo.jpa.JpaReportRepository;
import com.example.petregistry.repo.jpa.JpaPetRepository;
import com.example.petregistry.repo.jpa.JpaReservationRepository;
import com.example.petregistry.repo.jpa.JpaReviewRepository;
import com.example.petregistry.repo.jpa.JpaServiceRepository;
import com.example.petregistry.repo.jpa.JpaUserRepository;
import com.example.petregistry.repo.memory.InMemoryCompanyRepository;
import com.example.petregistry.repo.memory.InMemoryPetRepository;
import com.example.petregistry.repo.memory.InMemoryReservationRepository;
import com.example.petregistry.repo.memory.InMemoryReviewRepository;
import com.example.petregistry.repo.memory.InMemoryServiceRepository;
import com.example.petregistry.repo.memory.InMemoryUserRepository;
import com.example.petregistry.repo.memory.SeedData;

/**
 * The one place that decides which storage is in use (memory or database).
 * Services call Repositories.pets() etc. every time, so they follow a switch.
 */
public final class Repositories {

    private static UserRepository users;
    private static CompanyRepository companies;
    private static ServiceRepository services;
    private static PetRepository pets;
    private static ReservationRepository reservations;
    private static ReviewRepository reviews;
    // Calendar, chat, report and comments exist only in the database (memory mode has no such data)
    private static CalendarRepository calendar;
    private static MessageRepository messages;
    private static ReportRepository reports;
    private static CommentRepository comments;

    private static boolean database;

    private Repositories() {
    }

    /** Fresh in-memory storage filled with seed data. Old in-memory data is thrown away. */
    public static void useMemory() {
        users = new InMemoryUserRepository();
        companies = new InMemoryCompanyRepository();
        services = new InMemoryServiceRepository();
        pets = new InMemoryPetRepository();
        reservations = new InMemoryReservationRepository();
        reviews = new InMemoryReviewRepository();
        SeedData.fill(users, companies, services, pets, reservations, reviews);
        calendar = null;
        messages = null;
        reports = null;
        comments = null;
        database = false;
    }

    /** Switches to the database (Hibernate/JPA). Call after JpaManager.connect(). */
    public static void useDatabase() {
        if (!JpaManager.isConnected()) {
            throw new IllegalStateException("Connect first: JpaManager.connect(...)");
        }
        users = new JpaUserRepository();
        companies = new JpaCompanyRepository();
        services = new JpaServiceRepository();
        pets = new JpaPetRepository();
        reservations = new JpaReservationRepository();
        reviews = new JpaReviewRepository();
        calendar = new JpaCalendarRepository();
        messages = new JpaMessageRepository();
        reports = new JpaReportRepository();
        comments = new JpaCommentRepository();
        database = true;
    }

    public static boolean isDatabase() {
        return database;
    }

    /** Runs several repository calls as one unit: all saved, or none. Database: SQL transaction; memory: just runs the work. */
    public static void inTransaction(Runnable work) {
        if (database) {
            JpaManager.inTransaction(work);
        } else {
            work.run();
        }
    }

    public static UserRepository users() {
        return ready(users);
    }

    public static CompanyRepository companies() {
        return ready(companies);
    }

    public static ServiceRepository services() {
        return ready(services);
    }

    public static PetRepository pets() {
        return ready(pets);
    }

    public static ReservationRepository reservations() {
        return ready(reservations);
    }

    public static ReviewRepository reviews() {
        return ready(reviews);
    }

    public static CalendarRepository calendar() {
        return databaseOnly(calendar);
    }

    public static MessageRepository messages() {
        return databaseOnly(messages);
    }

    public static ReportRepository reports() {
        return databaseOnly(reports);
    }

    public static CommentRepository comments() {
        return databaseOnly(comments);
    }

    private static <R> R databaseOnly(R repository) {
        if (repository == null) {
            throw new IllegalStateException("Ši funkcija veikia tik prisijungus prie duomenų bazės (meniu Duomenų bazė → Prisijungti)");
        }
        return repository;
    }

    /** A clear error instead of a NullPointerException somewhere later. */
    private static <R> R ready(R repository) {
        if (repository == null) {
            throw new IllegalStateException("Storage is not chosen yet: call Repositories.useMemory() first");
        }
        return repository;
    }
}
