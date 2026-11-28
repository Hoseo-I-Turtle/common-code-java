package com.iturtle.integration.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TestSoftDeleteFileRepository extends JpaRepository<TestSoftDeleteFile, Long> {
}
