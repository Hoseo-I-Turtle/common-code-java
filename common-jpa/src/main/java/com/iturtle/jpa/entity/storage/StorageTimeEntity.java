package com.iturtle.jpa.entity.storage;

import com.iturtle.jpa.entity.TimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

/**
 * 오브젝트 스토리지에 올린 파일의 기록. {@link TimeEntity}(생성 · 수정 시각)에 파일 정보만 더한다.
 * <p>
 * {@link StorageEntity} 와 달리 생성자 · 대상을 두지 않는다 — 누가 만들고 고쳤는지(감사자 타입 포함), 어느 대상에 언제 붙는지는
 * 사용처마다 달라 자식 엔티티가 직접 선언한다. 지우는 대신 남겨야 하면 {@link SoftDeleteStorageEntity} 를 상속한다.
 * 열 이름이 다르면 자식 엔티티에서 {@code @AttributeOverride} 로 맞춘다.
 * <pre>
 * &#64;Entity
 * &#64;AttributeOverride(name = "storageKey", column = &#64;Column(name = "object_key"))
 * public class Document extends StorageTimeEntity {
 *     &#64;Id &#64;GeneratedValue
 *     private Long id;
 *
 *     private Long ownerId;   // 대상은 사용처가 정한다 — 비워 두었다가 나중에 붙여도 된다
 *
 *     &#64;CreatedBy
 *     private Long createdBy; // 감사자 타입도 사용처가 정한다
 * }
 * </pre>
 */
@Getter
@SuperBuilder
@MappedSuperclass
public abstract class StorageTimeEntity extends TimeEntity {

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

    protected StorageTimeEntity() {
    }

    protected StorageTimeEntity(String storageKey, String originalFilename, String contentType, long sizeBytes) {
        this.storageKey = storageKey;
        this.originalFilename = originalFilename;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
    }
}
