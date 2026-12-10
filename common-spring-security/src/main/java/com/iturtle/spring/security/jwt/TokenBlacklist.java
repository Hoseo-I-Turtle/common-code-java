package com.iturtle.spring.security.jwt;

import com.nimbusds.jwt.JWTClaimsSet;

import java.time.Clock;
import java.time.Duration;

/** @deprecated 토큰 폐기 서비스는 {@link TokenBlacklistService}를 구현한다. */
@Deprecated
public interface TokenBlacklist extends TokenBlacklistService {

    static Duration remainingLifetime(JWTClaimsSet claims) {
        return TokenBlacklistService.remainingLifetime(claims);
    }

    static Duration remainingLifetime(JWTClaimsSet claims, Clock clock) {
        return TokenBlacklistService.remainingLifetime(claims, clock);
    }
}
