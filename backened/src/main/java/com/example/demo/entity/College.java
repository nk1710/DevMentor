package com.example.demo.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "colleges", uniqueConstraints = {
    @UniqueConstraint(columnNames = "email")
}, indexes = {
    @Index(name = "idx_college_email", columnList = "email"),
    @Index(name = "idx_college_plan", columnList = "plan")
})
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class College {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 200, nullable = false)
    private String name;
    @Column(unique = true, nullable = false)
    private String email;
    @JsonIgnore
    private String password;
    @Column(length = 20)
    private String phone;
    @Column(length = 500)
    private String address;
    @Column(length = 100)
    private String city;
    @Column(length = 100)
    private String contactPerson;
    /** NONE, BASIC, PRO, ENTERPRISE. */
    private String plan;
    private Boolean isActive;
    /** ISO date (yyyy-MM-dd), inclusive. */
    private String subscriptionExpiry;
    private Boolean emailVerified;
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }

    public boolean isVerified() { return !Boolean.FALSE.equals(emailVerified); }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPassword() { return password; }
    public void setPassword(String p) { this.password = p; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getAddress() { return address; }
    public void setAddress(String a) { this.address = a; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getContactPerson() { return contactPerson; }
    public void setContactPerson(String cp) { this.contactPerson = cp; }
    public String getPlan() { return plan; }
    public void setPlan(String plan) { this.plan = plan; }
    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }
    public String getSubscriptionExpiry() { return subscriptionExpiry; }
    public void setSubscriptionExpiry(String s) { this.subscriptionExpiry = s; }
    public Boolean getEmailVerified() { return emailVerified; }
    public void setEmailVerified(Boolean emailVerified) { this.emailVerified = emailVerified; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
