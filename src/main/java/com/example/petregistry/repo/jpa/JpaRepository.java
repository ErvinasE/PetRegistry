package com.example.petregistry.repo.jpa;

import com.example.petregistry.db.JpaManager;
import com.example.petregistry.model.BaseEntity;
import com.example.petregistry.repo.Repository;
import org.hibernate.Session;
import org.hibernate.query.Query;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The shared part of every Hibernate repository: find, create, update, delete for one entity class.
 * The special searches are written in HQL (Hibernate's query language: like SQL, but with class and field names).
 * The Session is opened and closed by JpaManager, never here.
 */
abstract class JpaRepository<T extends BaseEntity> implements Repository<T> {

    private final Class<T> type;

    JpaRepository(Class<T> type) {
        this.type = type;
    }

    @Override
    public List<T> findAll() {
        return JpaManager.call(s -> s.createQuery("from " + type.getSimpleName() + " e order by e.id", type).getResultList());
    }

    @Override
    public Optional<T> findById(int id) {
        return JpaManager.call(s -> Optional.ofNullable(s.find(type, id)));
    }

    /** persist = "make this new object a row". The generated id is written back into the object. */
    @Override
    public T create(T entity) {
        JpaManager.run(s -> s.persist(entity));
        return entity;
    }

    /**
     * merge = "copy the state of this object onto the row with the same id".
     * Our objects come from an old, closed Session (they are "detached"), so persist would not work.
     */
    @Override
    public void update(T entity) {
        JpaManager.run(s -> s.merge(entity));
    }

    @Override
    public void delete(int id) {
        JpaManager.run(s -> {
            T found = s.find(type, id);
            if (found != null) {
                s.remove(found);
            }
        });
    }

    // ----------------------------------------------------------------- helpers for the searches

    /** Builds "from X e where 1 = 1 and ... order by e.id" step by step, with named parameters (no SQL injection). */
    static final class Where {
        private final StringBuilder hql;
        private final Map<String, Object> params = new java.util.LinkedHashMap<>();
        private int counter;

        Where(String from) {
            hql = new StringBuilder(from).append(" where 1 = 1");
        }

        /** Adds " and <condition>" where ":?" is replaced by a new parameter holding the value. */
        Where and(String condition, Object value) {
            String name = "p" + counter++;
            hql.append(" and ").append(condition.replace(":?", ":" + name));
            params.put(name, value);
            return this;
        }

        /** One text filter over several fields: (f1 like :p or f2 like :p ...). Empty text = no filter. */
        Where textIn(String text, String... fields) {
            if (text == null || text.isBlank()) {
                return this;
            }
            String name = "p" + counter++;
            List<String> parts = new ArrayList<>();
            for (String field : fields) {
                parts.add(field + " like :" + name + " escape '!'");
            }
            hql.append(" and (").append(String.join(" or ", parts)).append(")");
            params.put(name, contains(text));
            return this;
        }

        Where raw(String condition) {
            hql.append(" and ").append(condition);
            return this;
        }

        <R> List<R> list(Session session, Class<R> resultType, String orderBy) {
            Query<R> query = session.createQuery(hql + " order by " + orderBy, resultType);
            params.forEach(query::setParameter);
            return query.getResultList();
        }
    }

    /** "%text%" for LIKE. ! % _ typed by the user are escaped, so "a_b" means the text a_b, not a wildcard. */
    static String contains(String text) {
        return "%" + text.trim().replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }
}
