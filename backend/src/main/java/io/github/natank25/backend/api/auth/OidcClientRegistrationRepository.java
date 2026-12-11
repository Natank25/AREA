package io.github.natank25.backend.api.auth;

import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

public final class OidcClientRegistrationRepository
        implements ClientRegistrationRepository, Iterable<ClientRegistration> {

    private final Map<String, ClientRegistration> registrations;

    OidcClientRegistrationRepository(Map<String, ClientRegistration> registrations) {
        this.registrations = Map.copyOf(registrations);
    }

    @Override
    public ClientRegistration findByRegistrationId(String registrationId) {
        return registrations.get(registrationId);
    }

    @Override
    public Iterator<ClientRegistration> iterator() {
        return registrations.values().iterator();
    }

    boolean contains(String registrationId) {
        return registrations.containsKey(registrationId);
    }

    Optional<ClientRegistration> find(String registrationId) {
        return Optional.ofNullable(findByRegistrationId(registrationId));
    }
}
