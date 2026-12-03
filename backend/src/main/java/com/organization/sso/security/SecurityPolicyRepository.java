package com.organization.sso.security;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SecurityPolicyRepository extends JpaRepository<SecurityPolicy, UUID> {

    Optional<SecurityPolicy> findByPolicyKey(String policyKey);
}
