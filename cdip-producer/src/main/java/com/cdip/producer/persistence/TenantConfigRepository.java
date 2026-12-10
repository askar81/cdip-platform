package com.cdip.producer.persistence;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TenantConfigRepository extends JpaRepository<TenantConfig, TenantConfigId> {

    List<TenantConfig> findAllByActiveTrue();
}
