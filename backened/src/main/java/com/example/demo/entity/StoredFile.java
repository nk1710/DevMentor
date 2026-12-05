package com.example.demo.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Uploaded file stored in the database, so uploads survive redeploys on hosts
 * with ephemeral disks (Render, Heroku, containers).
 */
@Entity
@Table(name = "stored_files")
public class StoredFile {

    /** Random, unguessable key, e.g. "3f2c...e1.pdf". */
    @Id
    @Column(length = 64)
    private String fileKey;

    @Column(nullable = false, length = 20)
    private String type;
    @Column(nullable = false, length = 50)
    private String contentType;
    @Column(length = 255)
    private String originalName;
    private long size;

    // A plain binary column (bytea on PostgreSQL, mediumblob on MySQL), not @Lob,
    // which PostgreSQL would store as a separate large object.
    @Column(nullable = false, length = 6 * 1024 * 1024)
    private byte[] data;

    private String ownerRole;
    private Long ownerId;
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }

    public String getFileKey() { return fileKey; }
    public void setFileKey(String fileKey) { this.fileKey = fileKey; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }
    public String getOriginalName() { return originalName; }
    public void setOriginalName(String originalName) { this.originalName = originalName; }
    public long getSize() { return size; }
    public void setSize(long size) { this.size = size; }
    public byte[] getData() { return data; }
    public void setData(byte[] data) { this.data = data; }
    public String getOwnerRole() { return ownerRole; }
    public void setOwnerRole(String ownerRole) { this.ownerRole = ownerRole; }
    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
