package com.example.petregistry.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * A public comment on the profile of a caretaker OR a company (requirement 13).
 * parent = the comment this one answers; that makes a tree of any depth.
 * removed = an administrator hid it: the text is not shown, but the answers stay.
 */
@Entity
@Table(name = "provider_comments")
public class ProviderComment extends BaseEntity {

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "caretaker_id")
    private Caretaker caretaker;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "company_id")
    private Company company;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "author_id")
    private User author;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "parent_id")
    private ProviderComment parent;

    private String body;
    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime editedAt;
    private boolean removed;

    public Caretaker getCaretaker() {
        return caretaker;
    }

    public Company getCompany() {
        return company;
    }

    public User getAuthor() {
        return author;
    }

    public ProviderComment getParent() {
        return parent;
    }

    public String getBody() {
        return body;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getEditedAt() {
        return editedAt;
    }

    /** An answer belongs to the same profile as the comment it answers. */
    public void answer(ProviderComment parent) {
        this.parent = parent;
        this.caretaker = parent.caretaker;
        this.company = parent.company;
    }

    public void setAuthor(User author) {
        this.author = author;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public void setEditedAt(LocalDateTime editedAt) {
        this.editedAt = editedAt;
    }

    public boolean isEdited() {
        return editedAt != null;
    }

    public void setRemoved(boolean removed) {
        this.removed = removed;
    }

    public boolean isRemoved() {
        return removed;
    }

    @Override
    public String toString() {
        return removed ? "[komentaras pašalintas]" : author + ": " + body;
    }
}
