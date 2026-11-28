package com.iturtle.integration.jpa;

import com.iturtle.jpa.entity.storage.SoftDeleteStorageEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import org.hibernate.annotations.SQLRestriction;

/**
 * 지우지 않고 남기며 누가 지웠는지는 사용처가 자기 타입으로 남기는 예.
 */
@Entity
@SQLRestriction("deleted_at is null")
public class TestSoftDeleteFile extends SoftDeleteStorageEntity {

    @Id
    @GeneratedValue
    private Long id;

    private Long deletedBy;

    protected TestSoftDeleteFile() {
    }

    TestSoftDeleteFile(String storageKey) {
        super(storageKey, "a.pdf", "application/pdf", 20);
    }

    void deleteBy(Long memberId) {
        delete();
        this.deletedBy = memberId;
    }

    Long getId() {
        return id;
    }
}
