package com.organization.sso.applications;

import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;

import java.util.UUID;

public class StatusAwareRegisteredClientRepository implements RegisteredClientRepository {

    private final RegisteredClientRepository delegate;
    private final OAuthClientRepository clientRepository;
    private final SsoApplicationRepository applicationRepository;

    public StatusAwareRegisteredClientRepository(RegisteredClientRepository delegate,
                                                 OAuthClientRepository clientRepository,
                                                 SsoApplicationRepository applicationRepository) {
        this.delegate = delegate;
        this.clientRepository = clientRepository;
        this.applicationRepository = applicationRepository;
    }

    @Override
    public void save(RegisteredClient registeredClient) {
        delegate.save(registeredClient);
    }

    @Override
    public RegisteredClient findById(String id) {
        RegisteredClient registeredClient = delegate.findById(id);
        if (registeredClient == null || !isActive(id, null)) {
            return null;
        }
        return registeredClient;
    }

    @Override
    public RegisteredClient findByClientId(String clientId) {
        RegisteredClient registeredClient = delegate.findByClientId(clientId);
        if (registeredClient == null || !isActive(registeredClient.getId(), clientId)) {
            return null;
        }
        return registeredClient;
    }

    private boolean isActive(String registeredClientId, String clientId) {
        OAuthClient client = null;
        if (clientId != null) {
            client = clientRepository.findByClientId(clientId).orElse(null);
        } else {
            try {
                client = clientRepository.findById(UUID.fromString(registeredClientId)).orElse(null);
            } catch (IllegalArgumentException ignored) {
                return false;
            }
        }
        if (client == null || client.getStatus() != ApplicationStatus.ACTIVE) {
            return false;
        }
        return applicationRepository.findById(client.getApplicationId())
                .map(application -> application.getStatus() == ApplicationStatus.ACTIVE)
                .orElse(false);
    }
}
