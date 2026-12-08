package com.example.petregistry.repo.jpa;

import com.example.petregistry.db.JpaManager;
import com.example.petregistry.model.ProviderComment;
import com.example.petregistry.repo.CommentRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class JpaCommentRepository implements CommentRepository {

    @Override
    public List<ProviderComment> findAll() {
        return JpaManager.call(s -> s.createQuery("from ProviderComment c order by c.createdAt, c.id",
                ProviderComment.class).getResultList());
    }

    @Override
    public Optional<ProviderComment> findById(int id) {
        return JpaManager.call(s -> Optional.ofNullable(s.find(ProviderComment.class, id)));
    }

    @Override
    public ProviderComment create(ProviderComment comment) {
        JpaManager.run(s -> s.persist(comment));
        return comment;
    }

    @Override
    public void update(ProviderComment comment) {
        JpaManager.run(s -> s.merge(comment));
    }

    @Override
    public void setRemoved(int id, boolean removed) {
        JpaManager.run(s -> {
            ProviderComment comment = s.find(ProviderComment.class, id);
            if (comment != null) {
                comment.setRemoved(removed);
            }
        });
    }

    /**
     * MySQL stops a cascade after 15 levels and the thread has no depth limit, so the rows are deleted here:
     * the newest first (an answer always has a bigger id than its parent), one by one.
     */
    @Override
    public void deleteBranch(int id) {
        JpaManager.run(s -> {
            List<ProviderComment> all = s.createQuery("from ProviderComment c", ProviderComment.class).getResultList();
            Map<Integer, List<ProviderComment>> children = new HashMap<>();
            ProviderComment root = null;
            for (ProviderComment c : all) {
                if (c.getId() == id) {
                    root = c;
                }
                if (c.getParent() != null) {
                    children.computeIfAbsent(c.getParent().getId(), k -> new ArrayList<>()).add(c);
                }
            }
            if (root == null) {
                return;
            }
            List<ProviderComment> branch = new ArrayList<>();
            List<ProviderComment> todo = new ArrayList<>(List.of(root));
            while (!todo.isEmpty()) {
                ProviderComment next = todo.remove(todo.size() - 1);
                branch.add(next);
                todo.addAll(children.getOrDefault(next.getId(), List.of()));
            }
            branch.sort((a, b) -> Integer.compare(b.getId(), a.getId()));
            for (ProviderComment c : branch) {
                s.remove(c);
                s.flush();
            }
        });
    }
}
