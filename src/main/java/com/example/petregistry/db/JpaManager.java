package com.example.petregistry.db;

import com.example.petregistry.model.Administrator;
import com.example.petregistry.model.Caretaker;
import com.example.petregistry.model.Company;
import com.example.petregistry.model.CompanyManager;
import com.example.petregistry.model.Incident;
import com.example.petregistry.model.Message;
import com.example.petregistry.model.Pet;
import com.example.petregistry.model.PetOwner;
import com.example.petregistry.model.ProviderComment;
import com.example.petregistry.model.Reservation;
import com.example.petregistry.model.ReservationPhoto;
import com.example.petregistry.model.Review;
import com.example.petregistry.model.Service;
import com.example.petregistry.model.TimeOff;
import com.example.petregistry.model.User;
import com.example.petregistry.model.WorkBreak;
import com.example.petregistry.model.WorkHours;
import jakarta.persistence.PersistenceException;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.TransientPropertyValueException;
import org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy;
import org.hibernate.cfg.Configuration;

import java.sql.SQLException;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Hibernate (JPA) for the desktop app: it holds the one shared SessionFactory (the "connection" to the database)
 * and gives the repositories a Session to work with.
 * <p>
 * A Session is Hibernate's unit of work: it loads and saves entities and remembers what it loaded.
 * Every repository call opens its own Session and closes it at the end, unless a transaction is running
 * (see {@link #inTransaction}): then all calls share the transaction's Session, and everything is saved together.
 * Compare: SessionFactory ~ a connection pool, Session ~ one DB connection with a cache, like a "database/sql" Tx in Go.
 */
public final class JpaManager {

    private static SessionFactory factory;
    /** The Session of the running transaction in this thread, or null when no transaction is running. */
    private static final ThreadLocal<Session> TRANSACTION = new ThreadLocal<>();

    private JpaManager() {
    }

    /**
     * Opens the connection. On failure throws DataAccessException and the old connection (if any) stays open.
     * The old connection is closed only after the new one works.
     */
    public static void connect(String url, String user, String password) {
        try {
            Configuration configuration = new Configuration()
                    .setProperty("jakarta.persistence.jdbc.url", url)
                    .setProperty("jakarta.persistence.jdbc.user", user)
                    .setProperty("jakarta.persistence.jdbc.password", password == null ? "" : password)
                    // helloWorld -> hello_world: the column names of docs/schema.sql
                    .setProperty("hibernate.physical_naming_strategy", CamelCaseToUnderscoresNamingStrategy.class.getName())
                    .setProperty("hibernate.connection.pool_size", "4")
                    .setProperty("hibernate.show_sql", "false");
            for (Class<?> type : new Class<?>[]{User.class, Administrator.class, CompanyManager.class, Caretaker.class,
                    PetOwner.class, Company.class, Service.class, Pet.class, Reservation.class, Review.class,
                    WorkHours.class, WorkBreak.class, TimeOff.class, Message.class, ReservationPhoto.class,
                    Incident.class, ProviderComment.class}) {
                configuration.addAnnotatedClass(type);
            }
            SessionFactory built = configuration.buildSessionFactory();
            try (Session session = built.openSession()) {
                session.createNativeQuery("select 1", Integer.class).getSingleResult();   // is the server really there?
            } catch (RuntimeException e) {
                built.close();
                throw e;
            }
            SessionFactory old = factory;
            factory = built;
            if (old != null) {
                old.close();
            }
        } catch (RuntimeException e) {
            throw new DataAccessException("Nepavyko prisijungti: " + rootMessage(e), e);
        }
    }

    /** Closes the connection if one is open. Safe to call many times (MainApp.stop() calls it too). */
    public static void disconnect() {
        if (factory == null) {
            return;
        }
        try {
            factory.close();
        } catch (RuntimeException e) {
            // Closing failed (e.g. the server is already gone). Nothing useful to do: we drop it anyway.
        } finally {
            factory = null;
            TRANSACTION.remove();
        }
    }

    public static boolean isConnected() {
        return factory != null && factory.isOpen();
    }

    /**
     * Runs one piece of database work and returns its result.
     * No transaction running: a new Session and its own small transaction (commit, or rollback on an error).
     * A transaction running: the work joins it.
     */
    public static <T> T call(Function<Session, T> work) {
        Session shared = TRANSACTION.get();
        try {
            if (shared != null) {
                return work.apply(shared);
            }
            try (Session session = openSession()) {
                Transaction transaction = session.beginTransaction();
                try {
                    T result = work.apply(session);
                    session.flush();
                    transaction.commit();
                    return result;
                } catch (RuntimeException e) {
                    rollback(transaction);
                    throw e;
                }
            }
        } catch (PersistenceException e) {   // HibernateException is a PersistenceException too
            throw translate(e);
        }
    }

    /** Same, for work without a result. */
    public static void run(Consumer<Session> work) {
        call(session -> {
            work.accept(session);
            return null;
        });
    }

    /**
     * Runs several repository calls as ONE transaction: commit all, or roll back all on an error.
     * If a transaction is already running, the work joins it.
     */
    public static void inTransaction(Runnable work) {
        if (TRANSACTION.get() != null) {
            work.run();
            return;
        }
        try (Session session = openSession()) {
            Transaction transaction = session.beginTransaction();
            TRANSACTION.set(session);
            try {
                work.run();
                session.flush();
                transaction.commit();
            } catch (RuntimeException e) {
                rollback(transaction);
                // Errors of our own (BusinessRuleException ...) pass through unchanged; only Hibernate errors are translated.
                if (e instanceof PersistenceException) {
                    throw translate(e);   // the caller still sees the original error as the "cause"
                }
                throw e;
            } finally {
                TRANSACTION.remove();
            }
        }
    }

    private static Session openSession() {
        if (!isConnected()) {
            throw new IllegalStateException("Neprisijungta prie duomenų bazės");
        }
        return factory.openSession();
    }

    private static void rollback(Transaction transaction) {
        try {
            if (transaction.isActive()) {
                transaction.rollback();
            }
        } catch (RuntimeException ignored) {
            // the original error is more important than a failed rollback
        }
    }

    /** A readable message for the user. The original error stays as the "cause" for debugging. */
    private static DataAccessException translate(RuntimeException e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof DataAccessException known) {
                return known;
            }
            if (t instanceof SQLException sql) {
                return DataAccessException.of(sql);
            }
            // Hibernate noticed before MySQL did: a row we delete is still pointed to by another loaded row
            if (t instanceof TransientPropertyValueException) {
                return new DataAccessException("Įrašo pašalinti negalima: jį naudoja kiti įrašai.", e);
            }
        }
        return new DataAccessException("Duomenų bazės klaida: " + rootMessage(e), e);
    }

    private static String rootMessage(Throwable e) {
        String message = e.getMessage();
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t.getMessage() != null) {
                message = t.getMessage();
            }
        }
        return message != null ? message : e.getClass().getSimpleName();
    }
}
