package com.example.petregistryapi.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// A public comment on the profile of a caretaker OR a company (exactly one of the two ids is filled).
// parent points to the comment this one answers: that makes a tree of any depth.
@Entity
@Table(name = "provider_comments")
public class ProviderComment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private Integer caretakerId;
    private Integer companyId;

    @ManyToOne(fetch = FetchType.LAZY)
    private User author;

    @ManyToOne(fetch = FetchType.LAZY)
    private ProviderComment parent;

    private String body;
    private LocalDateTime createdAt;
    private LocalDateTime editedAt;
    private boolean removed;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Integer getId() { return id; }
    public Integer getCaretakerId() { return caretakerId; }
    public Integer getCompanyId() { return companyId; }
    public User getAuthor() { return author; }
    public ProviderComment getParent() { return parent; }
    public String getBody() { return body; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getEditedAt() { return editedAt; }
    public boolean isRemoved() { return removed; }

    public void setCaretakerId(Integer caretakerId) { this.caretakerId = caretakerId; }
    public void setCompanyId(Integer companyId) { this.companyId = companyId; }
    public void setAuthor(User author) { this.author = author; }
    public void setParent(ProviderComment parent) { this.parent = parent; }
    public void setBody(String body) { this.body = body; }
    public void setEditedAt(LocalDateTime editedAt) { this.editedAt = editedAt; }
    public void setRemoved(boolean removed) { this.removed = removed; }
}
