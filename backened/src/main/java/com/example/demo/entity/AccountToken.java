package com.example.demo.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** One-time token for password reset or email verification. Only a SHA-256 hash is stored. */
@Entity
@Table(name = "account_tokens", indexes = {
    @Index(name = "idx_token_hash", columnList = "tokenHash", unique = true)
})
public class AccountToken {

    public static final String PASSWORD_RESET = "PASSWORD_RESET";
    public static final String EMAIL_VERIFY = "EMAIL_VERIFY";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 64)
    private String tokenHash;
    /** USER, MENTOR or COLLEGE */
    @Column(nullable = false)
    private String accountType;
    @Column(nullable = false)
    private Long accountId;
    @Column(nullable = false)
    private String purpose;
    @Column(nullable = false)
    private LocalDateTime expiresAt;
    private LocalDateTime usedAt;

    public Long getId() { return id; }
    public String getTokenHash() { return tokenHash; }
    public void setTokenHash(String tokenHash) { this.tokenHash = tokenHash; }
    public String getAccountType() { return accountType; }
    public void setAccountType(String accountType) { this.accountType = accountType; }
    public Long getAccountId() { return accountId; }
    public void setAccountId(Long accountId) { this.accountId = accountId; }
    public String getPurpose() { return purpose; }
    public void setPurpose(String purpose) { this.purpose = purpose; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }
    public LocalDateTime getUsedAt() { return usedAt; }
    public void setUsedAt(LocalDateTime usedAt) { this.usedAt = usedAt; }
}
