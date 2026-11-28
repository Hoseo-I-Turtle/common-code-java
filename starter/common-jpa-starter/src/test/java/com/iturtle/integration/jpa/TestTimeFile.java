package com.iturtle.integration.jpa;

import com.iturtle.jpa.entity.storage.StorageTimeEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;

/**
 * 열 이름을 사용처에 맞춰 바꾸고(storageKey → object_key) 대상을 나중에 붙이는 예.
 */
@Entity
@AttributeOverride(name = "storageKey", column = @Column(name = "object_key", nullable = false, updatable = false, unique = true))
public class TestTimeFile extends StorageTimeEntity {

    @Id
    @GeneratedValue
    private Long id;

    private Long ownerId;

    protected TestTimeFile() {
    }

    TestTimeFile(String storageKey) {
        super(storageKey, "a.png", "image/png", 10);
    }

    void attachTo(Long ownerId) {
        this.ownerId = ownerId;
    }

    Long getOwnerId() {
        return ownerId;
    }
}
