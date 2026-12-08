package com.example.petregistry.repo;

import com.example.petregistry.model.ProviderComment;

import java.util.List;
import java.util.Optional;

/** Public comments on caretakers and companies (requirement 13). Database only. */
public interface CommentRepository {

    /** All comments, oldest first. */
    List<ProviderComment> findAll();

    Optional<ProviderComment> findById(int id);

    ProviderComment create(ProviderComment comment);

    /** Saves a new text (body and editedAt). */
    void update(ProviderComment comment);

    /** Hides the text, keeps the replies. */
    void setRemoved(int id, boolean removed);

    /** Deletes the comment and all replies below it. The newest rows go first (the foreign key needs it). */
    void deleteBranch(int id);
}
