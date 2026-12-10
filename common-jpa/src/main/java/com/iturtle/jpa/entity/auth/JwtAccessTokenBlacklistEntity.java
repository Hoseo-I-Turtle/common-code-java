package com.iturtle.jpa.entity.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * 폐기된 액세스 토큰의 식별자와 차단을 유지할 시각을 저장한다.
 * 이 클래스를 상속하는 엔티티에 {@code @SuperBuilder}를 선언하면 두 필드를 빌더에서 설정할 수 있다.
 */
@Getter
@MappedSuperclass
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuperBuilder
public abstract class JwtAccessTokenBlacklistEntity {

    @Id
    @Column(nullable = false, updatable = false, length = 16)
    private UUID jti;

    @Column(nullable = false)
    private Instant expiresAt;
}
