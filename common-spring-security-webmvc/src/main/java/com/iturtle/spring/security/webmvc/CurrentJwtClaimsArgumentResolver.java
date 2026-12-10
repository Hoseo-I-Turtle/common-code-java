package com.iturtle.spring.security.webmvc;

import com.iturtle.spring.security.jwt.VerifiedJwtClaims;
import com.nimbusds.jwt.JWTClaimsSet;
import org.springframework.core.MethodParameter;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

public class CurrentJwtClaimsArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentJwtClaims.class);
    }

    @Override
    public VerifiedJwtClaims resolveArgument(MethodParameter parameter, ModelAndViewContainer container,
                                             NativeWebRequest request, WebDataBinderFactory binderFactory) {
        if (parameter.getParameterType() != VerifiedJwtClaims.class) {
            throw new IllegalStateException("@CurrentJwtClaims 인자 타입은 VerifiedJwtClaims여야 합니다.");
        }

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getDetails() instanceof JWTClaimsSet claims)) {
            throw new AuthenticationCredentialsNotFoundException("검증된 JWT가 필요합니다.");
        }

        return new VerifiedJwtClaims(claims.getSubject(), claims.getJWTID(), claims.getExpirationTime().toInstant());
    }
}
