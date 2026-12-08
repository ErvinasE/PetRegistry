package com.example.petregistryapi.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// All 4 kinds of user share the `users` table. The `role` column says which subclass a row is.
@Entity
@Table(name = "users")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "role", discriminatorType = DiscriminatorType.STRING)
public abstract class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)   // MySQL AUTO_INCREMENT makes the id
    private Integer id;

    private String username;
    private String passwordHash;          // column password_hash
    private String email;
    private String firstName;
    private String lastName;
    private String phone;
    private boolean blocked;
    private LocalDateTime createdAt;

    // Hibernate calls this just before the INSERT.
    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Integer getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public String getEmail() { return email; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getFullName() { return firstName + " " + lastName; }
    public String getPhone() { return phone; }
    public boolean isBlocked() { return blocked; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void setUsername(String username) { this.username = username; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public void setEmail(String email) { this.email = email; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public void setPhone(String phone) { this.phone = phone; }
    public void setBlocked(boolean blocked) { this.blocked = blocked; }

    // Each subclass says which role it is (the `role` column holds the same value).
    public abstract Role getRole();
}
