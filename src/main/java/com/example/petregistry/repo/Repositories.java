package com.example.petregistry.repo;

import com.example.petregistry.db.JpaManager;
import com.example.petregistry.repo.jpa.JpaCalendarRepository;
import com.example.petregistry.repo.jpa.JpaCommentRepository;
import com.example.petregistry.repo.jpa.JpaCompanyRepository;
import com.example.petregistry.repo.jpa.JpaMessageRepository;
import com.example.petregistry.repo.jpa.JpaPetRepository;
import com.example.petregistry.repo.jpa.JpaReportRepository;
import com.example.petregistry.repo.jpa.JpaReservationRepository;
import com.example.petregistry.repo.jpa.JpaReviewRepository;
import com.example.petregistry.repo.jpa.JpaServiceRepository;
import com.example.petregistry.repo.jpa.JpaUserRepository;

/**
 * The one place the services get their repositories from. All data lives in the database (Hibernate/JPA);
 * the program does not start before the connection is made (see MainApp).
 * Services call Repositories.pets() etc. every time, so they always use the current repository.
 */
public final class Repositories {

    private static UserRepository users;
    private static CompanyRepository companies;
    private static ServiceRepository services;
    private static PetRepository pets;
    private static ReservationRepository reservations;
    private static ReviewRepository reviews;
    private static CalendarRepository calendar;
    private static MessageRepository messages;
    private static ReportRepository reports;
    private static CommentRepository comments;

    private Repositories() {
    }

    /** Creates the repositories. Call after JpaManager.connect(). */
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
    }

    /** Runs several repository calls as one unit: all saved, or none (a database transaction). */
    public static void inTransaction(Runnable work) {
        JpaManager.inTransaction(work);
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
        return ready(calendar);
    }

    public static MessageRepository messages() {
        return ready(messages);
    }

    public static ReportRepository reports() {
        return ready(reports);
    }

    public static CommentRepository comments() {
        return ready(comments);
    }

    /** A clear error instead of a NullPointerException somewhere later. */
    private static <R> R ready(R repository) {
        if (repository == null) {
            throw new IllegalStateException("Not connected to the database yet: call Repositories.useDatabase() first");
        }
        return repository;
    }
}
