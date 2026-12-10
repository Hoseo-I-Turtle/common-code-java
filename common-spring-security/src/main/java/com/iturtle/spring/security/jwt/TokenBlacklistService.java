package com.iturtle.spring.security.jwt;

import com.nimbusds.jwt.JWTClaimsSet;

import java.time.Clock;
import java.time.Duration;

/**
 * 토큰을 폐기하고 폐기 여부를 확인한다. 저장 방식은 사용하는 서비스에서 구현한다.
 * 개별 토큰은 jti로, 회원의 모든 토큰은 sub와 iat를 사용해 판별할 수 있다.
 */
public interface TokenBlacklistService {

    void revoke(JWTClaimsSet claims);

    boolean isRevoked(JWTClaimsSet claims);

    /** 토큰이 만료될 때까지 남은 시간. 이미 만료되었으면 0이다. */
    static Duration remainingLifetime(JWTClaimsSet claims) {
        return remainingLifetime(claims, Clock.systemUTC());
    }

    static Duration remainingLifetime(JWTClaimsSet claims, Clock clock) {
        if (claims.getExpirationTime() == null) {
            return Duration.ZERO;
        }
        Duration remaining = Duration.between(clock.instant(), claims.getExpirationTime().toInstant());
        return remaining.isNegative() ? Duration.ZERO : remaining;
    }
}
