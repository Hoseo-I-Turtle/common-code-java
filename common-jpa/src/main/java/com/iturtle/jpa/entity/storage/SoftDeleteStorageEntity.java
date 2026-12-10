package com.iturtle.jpa.entity.storage;

import com.iturtle.jpa.entity.SoftDeleteTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

/**
 * 오브젝트 스토리지에 올린 파일의 기록을 지우지 않고 남긴다(soft delete). {@link SoftDeleteTimeEntity}(생성 · 수정 · 삭제 시각)에
 * 파일 정보만 더한다. 칸은 {@link StorageTimeEntity} 와 같다.
 * <p>
 * 생성자 · 삭제자 · 대상은 두지 않는다 — 사용처가 감사자 타입과 함께 직접 선언한다. 삭제된 행을 조회에서 빼려면 자식 엔티티에
 * {@code @SQLRestriction("deleted_at is null")} 을 붙인다. 객체 본문을 스토리지에서 지우는 일은 서비스가 한다.
 * <pre>
 * &#64;Entity
 * &#64;SQLRestriction("deleted_at is null")
 * public class StoredFile extends SoftDeleteStorageEntity {
 *     &#64;Id &#64;GeneratedValue
 *     private Long id;
 *
 *     private Long deletedBy; // 누가 지웠는지는 사용처가 남긴다
 * }
 * </pre>
 */
@Getter
@SuperBuilder
@MappedSuperclass
public abstract class SoftDeleteStorageEntity extends SoftDeleteTimeEntity {

    /**
     * 스토리지 안에서 파일을 가리키는 키 (예: posts/2026/10/uuid.png).
     */
    @Column(nullable = false, updatable = false, unique = true)
    private String storageKey;

    @Column(updatable = false)
    private String originalFilename;

    /**
     * MIME 타입 (예: image/png).
     */
    @Column(updatable = false)
    private String contentType;

    @Column(nullable = false, updatable = false)
    private long sizeBytes;

    protected SoftDeleteStorageEntity() {
    }

    protected SoftDeleteStorageEntity(String storageKey, String originalFilename, String contentType, long sizeBytes) {
        this.storageKey = storageKey;
        this.originalFilename = originalFilename;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
    }
}
