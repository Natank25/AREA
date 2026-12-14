package io.github.natank25.backend.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;

/** Admin-controlled state of a service. Triggers and reactions are defined in code. */
@Entity
@Table(schema = "catalog", name = "services")
public class CatalogService {

    @Id
    @Column(nullable = false, updatable = false)
    private String key;

    @Column(nullable = false, updatable = false)
    private boolean requiresOauth;

    private Instant disabledAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected CatalogService() {}

    public CatalogService(String key, boolean requiresOauth) {
        this.key = key;
        this.requiresOauth = requiresOauth;
    }

    public String getKey() {
        return key;
    }

    public boolean isRequiresOauth() {
        return requiresOauth;
    }

    public Instant getDisabledAt() {
        return disabledAt;
    }

    public void setDisabledAt(Instant disabledAt) {
        this.disabledAt = disabledAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
