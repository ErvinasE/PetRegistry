package com.example.petregistry.repo.jpa;

import com.example.petregistry.db.JpaManager;
import com.example.petregistry.model.Caretaker;
import com.example.petregistry.model.CompanyManager;
import com.example.petregistry.model.PetOwner;
import com.example.petregistry.model.Role;
import com.example.petregistry.model.User;
import com.example.petregistry.repo.UserRepository;

import java.util.List;
import java.util.Optional;

/** Users with Hibernate. User and its 4 subclasses are ONE table; Hibernate picks the class from the "role" column. */
public class JpaUserRepository extends JpaRepository<User> implements UserRepository {

    public JpaUserRepository() {
        super(User.class);
    }

    /**
     * The blocked filter runs in HQL. The role and text filters run in Java (the role is the discriminator column, not a field), because the company name of a
     * manager or caretaker is a field of the subclasses only (the list of users is small, so this is fast enough).
     */
    @Override
    public List<User> search(String text, Role role, Boolean blocked) {
        List<User> found = JpaManager.call(s -> {
            Where where = new Where("from User u");
            if (blocked != null) {
                where.and("u.blocked = :?", blocked);
            }
            return where.list(s, User.class, "u.id");
        });
        String needle = text == null ? "" : text.trim().toLowerCase();
        return found.stream()
                .filter(u -> role == null || u.getRole() == role)
                .filter(u -> needle.isEmpty() || matches(u, needle))
                .toList();
    }

    private static boolean matches(User user, String needle) {
        String company = "";
        if (user instanceof CompanyManager manager && manager.getCompany() != null) {
            company = manager.getCompany().getName();
        } else if (user instanceof Caretaker caretaker && caretaker.getCompany() != null) {
            company = caretaker.getCompany().getName();
        }
        String all = String.join("\n",nullToEmpty(user.getUsername()), nullToEmpty(user.getFirstName()) + " "
                + nullToEmpty(user.getLastName()), nullToEmpty(user.getEmail()), nullToEmpty(user.getPhone()),
                nullToEmpty(company));
        return all.toLowerCase().contains(needle);
    }

    private static String nullToEmpty(String text) {
        return text == null ? "" : text;
    }

    @Override
    public int countManagersOf(int companyId) {
        return JpaManager.call(s -> s.createQuery(
                "select count(m) from CompanyManager m where m.company.id = :c", Long.class)
                .setParameter("c", companyId).getSingleResult().intValue());
    }

    @Override
    public Optional<User> findByUsername(String username) {
        if (username == null) {
            return Optional.empty();
        }
        return JpaManager.call(s -> s.createQuery("from User u where u.username = :v", User.class)
                .setParameter("v", username).uniqueResultOptional());
    }

    @Override
    public Optional<User> findByEmail(String email) {
        if (email == null) {
            return Optional.empty();
        }
        return JpaManager.call(s -> s.createQuery("from User u where u.email = :v", User.class)
                .setParameter("v", email).uniqueResultOptional());
    }

    @Override
    public List<PetOwner> findOwners() {
        return JpaManager.call(s -> s.createQuery("from PetOwner o order by o.id", PetOwner.class).getResultList());
    }

    @Override
    public List<Caretaker> findCaretakers(Integer companyId) {
        return JpaManager.call(s -> companyId == null
                ? s.createQuery("from Caretaker c order by c.id", Caretaker.class).getResultList()
                : s.createQuery("from Caretaker c where c.company.id = :c order by c.id", Caretaker.class)
                .setParameter("c", companyId).getResultList());
    }
}
