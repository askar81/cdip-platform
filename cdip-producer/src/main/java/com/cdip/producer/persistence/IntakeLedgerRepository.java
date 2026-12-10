package com.cdip.producer.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

public interface IntakeLedgerRepository extends JpaRepository<IntakeLedgerEntry, Long> {
}
