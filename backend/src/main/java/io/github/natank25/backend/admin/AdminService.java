package io.github.natank25.backend.admin;

import io.github.natank25.backend.auth.User;
import io.github.natank25.backend.auth.UserRepository;
import io.github.natank25.backend.catalog.CatalogService;
import io.github.natank25.backend.catalog.CatalogServiceRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("api")
public class AdminService {

    private final UserRepository users;
    private final CatalogServiceRepository services;
    private final AuditEventRepository auditEvents;

    public AdminService(UserRepository users, CatalogServiceRepository services, AuditEventRepository auditEvents) {
        this.users = users;
        this.services = services;
        this.auditEvents = auditEvents;
    }

    @Transactional(readOnly = true)
    public List<User> users() {
        return users.findAllByOrderByUsernameAsc();
    }

    @Transactional
    public User setUserDisabled(UUID actorId, UUID userId, boolean disabled) {
        User user =
                users.findById(userId).orElseThrow(() -> new AdminResourceNotFoundException("User", userId.toString()));
        boolean wasDisabled = user.getDisabledAt() != null;
        if (wasDisabled == disabled) {
            return user;
        }
        user.setDisabledAt(disabled ? Instant.now() : null);
        User saved = users.save(user);
        auditEvents.save(new AuditEvent(
                actorId,
                disabled ? "user.disable" : "user.enable",
                "user",
                userId.toString(),
                Map.of("disabled", disabled)));
        return saved;
    }

    @Transactional(readOnly = true)
    public List<CatalogService> services() {
        return services.findAllByOrderByKeyAsc();
    }

    @Transactional
    public CatalogService setServiceDisabled(UUID actorId, String serviceId, boolean disabled) {
        CatalogService service = services.findById(serviceId)
                .orElseThrow(() -> new AdminResourceNotFoundException("Service", serviceId));
        boolean wasDisabled = service.getDisabledAt() != null;
        if (wasDisabled == disabled) {
            return service;
        }
        service.setDisabledAt(disabled ? Instant.now() : null);
        CatalogService saved = services.save(service);
        auditEvents.save(new AuditEvent(
                actorId,
                disabled ? "service.disable" : "service.enable",
                "service",
                serviceId,
                Map.of("disabled", disabled)));
        return saved;
    }

    @Transactional(readOnly = true)
    public Page<AuditEvent> auditEvents(Pageable pageable) {
        return auditEvents.findAllByOrderByCreatedAtDescIdDesc(pageable);
    }
}
