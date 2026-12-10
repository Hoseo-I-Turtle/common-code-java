package com.iturtle.spring.security.jwt;

import java.time.Instant;

/** 인증에 사용된 JWT에서 서비스에 전달하는 표준 클레임이다. */
public record VerifiedJwtClaims(String subject, String tokenId, Instant expiresAt) {
}
