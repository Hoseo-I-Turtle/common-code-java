package com.iturtle.spring.security.webmvc.autoconfigure;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.iturtle.spring.security.webmvc.ApiAccessDeniedHandler;
import com.iturtle.spring.security.webmvc.ApiAuthenticationEntryPoint;
import com.iturtle.spring.security.webmvc.CurrentJwtClaimsArgumentResolver;
import com.iturtle.spring.security.webmvc.JsonBodyWriter;
import com.iturtle.spring.security.webmvc.SecurityErrorResponseWriter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

/**
 * Security 오류를 ApiBaseResponse 로 응답하는 빈을 등록한다. 각 빈은 같은 타입의 빈을 등록하면 대체된다.
 * <p>
 * 필터 단계(인증 실패 / 권한 없음 / JWT)는 서비스가 SecurityFilterChain 에 직접 연결한다.
 * JwtAuthenticationFilter 는 빈이 아니므로 체인 설정에서 만든다.
 * <pre>
 * &#64;Bean
 * SecurityFilterChain securityFilterChain(HttpSecurity http, JwtProviders jwtProviders,
 *                                         SecurityErrorResponseWriter writer,
 *                                         UserDetailsService userDetailsService,   // 서비스가 구현
 *                                         TokenBlacklistService tokenBlacklistService,           // 서비스가 구현
 *                                         AuthenticationEntryPoint entryPoint,
 *                                         AccessDeniedHandler accessDeniedHandler) throws Exception {
 *     return http
 *             .csrf(AbstractHttpConfigurer::disable)
 *             .sessionManagement(session -&gt; session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
 *             .authorizeHttpRequests(auth -&gt; auth
 *                     .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()   // /error 응답이 401 로 바뀌지 않게
 *                     .anyRequest().authenticated())
 *             .exceptionHandling(handling -&gt; handling
 *                     .authenticationEntryPoint(entryPoint)
 *                     .accessDeniedHandler(accessDeniedHandler))
 *             .addFilterBefore(new JwtAuthenticationFilter(jwtProviders.get("access"), writer, userDetailsService),
 *                     UsernamePasswordAuthenticationFilter.class)
 *             // 토큰 무효화(로그아웃)를 쓰면 TokenBlacklistService 를 구현하고 인증 필터 앞에 둔다
 *             .addFilterBefore(new JwtBlacklistFilter(jwtProviders.get("access"), tokenBlacklistService, writer),
 *                     JwtAuthenticationFilter.class)
 *             .build();
 * }
 * </pre>
 * 컨트롤러 단계(@PreAuthorize 거부 등)는 전역 예외 핸들러(AbstractGlobalExceptionHandler)가 처리한다.
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(AuthenticationEntryPoint.class)
@Import({CommonSecurityWebMvcAutoConfiguration.Jackson3Configuration.class,
        CommonSecurityWebMvcAutoConfiguration.Jackson2Configuration.class})
public class CommonSecurityWebMvcAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public SecurityErrorResponseWriter securityErrorResponseWriter(JsonBodyWriter jsonBodyWriter) {
        return new SecurityErrorResponseWriter(jsonBodyWriter);
    }

    @Bean
    @ConditionalOnMissingBean
    public AuthenticationEntryPoint apiAuthenticationEntryPoint(SecurityErrorResponseWriter writer) {
        return new ApiAuthenticationEntryPoint(writer);
    }

    @Bean
    @ConditionalOnMissingBean
    public AccessDeniedHandler apiAccessDeniedHandler(SecurityErrorResponseWriter writer) {
        return new ApiAccessDeniedHandler(writer);
    }

    @Bean
    WebMvcConfigurer currentJwtClaimsWebMvcConfigurer() {
        return new WebMvcConfigurer() {
            @Override
            public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
                resolvers.add(new CurrentJwtClaimsArgumentResolver());
            }
        };
    }

    // @Import 순서대로 평가되므로 Jackson 3 이 있으면 Jackson 3 을 쓴다.
    // Jackson 타입은 이 안에서만 참조해 없어도 클래스 로딩이 깨지지 않는다
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "tools.jackson.databind.json.JsonMapper")
    static class Jackson3Configuration {

        @Bean
        @ConditionalOnMissingBean
        JsonBodyWriter jackson3BodyWriter(ObjectProvider<JsonMapper> jsonMapper) {
            return jsonMapper.getIfAvailable(() -> JsonMapper.builder().build())::writeValue;
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "com.fasterxml.jackson.databind.ObjectMapper")
    static class Jackson2Configuration {

        @Bean
        @ConditionalOnMissingBean
        JsonBodyWriter jackson2BodyWriter(ObjectProvider<ObjectMapper> objectMapper) {
            return objectMapper.getIfAvailable(ObjectMapper::new)::writeValue;
        }
    }
}
