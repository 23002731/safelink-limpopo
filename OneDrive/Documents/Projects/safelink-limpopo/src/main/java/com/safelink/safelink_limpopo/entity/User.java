/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.safelink.safelink_limpopo.entity;

/**
 *
 * @author matha
 */

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "app_users")

public class User {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(nullable = false)
    private LocalDateTime dateRegistered;

    // Has the user clicked the link in the verification email?
    // The database default is TRUE on purpose: when Hibernate adds this column to the
    // existing app_users table, every EXISTING user becomes verified (nobody is locked out).
    // New users are saved with an explicit false (the Java default below), so they must verify.
    @Column(name = "email_verified", nullable = false, columnDefinition = "boolean not null default true")
    private boolean emailVerified = false;

    // Is the account switched on? An administrator can deactivate an account (it cannot log in, and
    // its old login tokens stop working). Same trick as emailVerified: the database default is TRUE,
    // so every EXISTING user stays active when Hibernate adds this column to the app_users table.
    @Column(name = "active", nullable = false, columnDefinition = "boolean not null default true")
    private boolean active = true;

    public User() {
        this.role = Role.COMMUNITY_MEMBER;
        this.dateRegistered = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public boolean isEmailVerified() { return emailVerified; }
    public void setEmailVerified(boolean emailVerified) { this.emailVerified = emailVerified; }

    public LocalDateTime getDateRegistered() { return dateRegistered; }
    public void setDateRegistered(LocalDateTime dateRegistered) { this.dateRegistered = dateRegistered; }

}
