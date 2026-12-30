package com.betterreads.users;

import com.betterreads.db.Timestamped;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

import org.hibernate.annotations.SQLRestriction;
import org.jspecify.annotations.Nullable;

@Entity
@Table(name = "app_user")
@SQLRestriction("deleted_at IS NULL")
@SuppressWarnings({"NullAway.Init", "PMD.DataClass"})
public class User extends Timestamped {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "email_verified_at")
    @Nullable
    private Instant emailVerifiedAt;

    @Column(name = "deleted_at")
    @Nullable
    private Instant deletedAt;

    @Column(name = "credential_version", nullable = false)
    private int credentialVersion;

    @Column(name = "signup_notice_sent_at")
    @Nullable
    private Instant signupNoticeSentAt;

    public Long getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(final String username) {
        this.username = username;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(final String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(final String passwordHash) {
        this.passwordHash = passwordHash;
    }

    @Nullable
    public Instant getEmailVerifiedAt() {
        return emailVerifiedAt;
    }

    public void setEmailVerifiedAt(@Nullable final Instant emailVerifiedAt) {
        this.emailVerifiedAt = emailVerifiedAt;
    }

    public void setDeletedAt(@Nullable final Instant deletedAt) {
        this.deletedAt = deletedAt;
    }

    public void bumpCredentialVersion() {
        this.credentialVersion++;
    }

    @Nullable
    public Instant getSignupNoticeSentAt() {
        return signupNoticeSentAt;
    }

    public void setSignupNoticeSentAt(@Nullable final Instant signupNoticeSentAt) {
        this.signupNoticeSentAt = signupNoticeSentAt;
    }
}
