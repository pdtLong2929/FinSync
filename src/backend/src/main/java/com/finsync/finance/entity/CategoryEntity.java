package com.finsync.finance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

@Entity
@Table(name = "categories")
public class CategoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 32)
    private String type;

    @Column(name = "icon_key", nullable = false, length = 50)
    private String iconKey = "category";

    @Column(name = "color_key", nullable = false, length = 30)
    private String colorKey = "violet";

    @Column(name = "archived_at")
    private Instant archivedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @Version
    @Column(nullable = false)
    private long version = 0L;

    protected CategoryEntity() {
    }

    public CategoryEntity(String name, String type, String iconKey, String colorKey) {
        Instant now = Instant.now();
        this.name = name;
        this.type = type;
        this.iconKey = iconKey == null || iconKey.isBlank() ? "category" : iconKey;
        this.colorKey = colorKey == null || colorKey.isBlank() ? "violet" : colorKey;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getType() {
        return type;
    }

    public String getIconKey() {
        return iconKey;
    }

    public String getColorKey() {
        return colorKey;
    }

    public Instant getArchivedAt() {
        return archivedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public long getVersion() {
        return version;
    }

    public void updateDetails(String name, String iconKey, String colorKey, Instant now) {
        if (name != null && !name.isBlank()) {
            this.name = name;
        }
        if (iconKey != null && !iconKey.isBlank()) {
            this.iconKey = iconKey;
        }
        if (colorKey != null && !colorKey.isBlank()) {
            this.colorKey = colorKey;
        }
        this.updatedAt = now;
    }

    public void archive(Instant now) {
        this.archivedAt = now;
        this.updatedAt = now;
    }

    public void restore(Instant now) {
        this.archivedAt = null;
        this.updatedAt = now;
    }
}
