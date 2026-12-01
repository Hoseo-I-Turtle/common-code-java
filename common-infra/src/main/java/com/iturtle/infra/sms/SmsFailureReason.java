package com.iturtle.infra.sms;

/**
 * 문자가 나가지 못한 이유. 업체 이름이 들어가지 않는 공통 사유다 — 업체마다 다른 오류 코드는 그 업체 어댑터가 이 값으로 바꾼다.
 * <p>
 * 두 가지 성질을 함께 든다.
 * <ul>
 *   <li>{@code retryable}: 같은 요청을 나중에 다시 보내면 성공할 수 있다.</li>
 *   <li>{@code fallbackSafe}: 업체가 <b>받지 않았음이 확실하다.</b> 다음 업체로 넘겨도 같은 문자가 두 번 가지 않는다.
 *       타임아웃처럼 받았는지 알 수 없는 실패는 false 다.</li>
 * </ul>
 */
public enum SmsFailureReason {

    /**
     * 번호 형식이 틀렸거나 없는 번호.
     */
    INVALID_NUMBER(false, false),

    /**
     * 허용한 국가가 아니다. 의도하지 않은 국가로 비용이 새는 것을 막는다.
     */
    COUNTRY_NOT_ALLOWED(false, false),

    /**
     * 발송이 꺼져 있다(iturtle.infra.sms.enabled=false).
     */
    SMS_DISABLED(false, false),

    /**
     * 이 국가로 보낼 수 있는 업체가 없다. 설정이 비었거나 업체가 이 국가를 지원하지 않는다.
     */
    PROVIDER_NOT_CONFIGURED(false, false),

    /**
     * 업체가 속도 제한으로 거절했다.
     */
    PROVIDER_THROTTLED(true, true),

    /**
     * 업체에 닿지 못했다(연결 실패 · 5xx).
     */
    PROVIDER_UNAVAILABLE(true, true),

    /**
     * 업체가 요청을 거절했다 — 인증 오류 · 계정 정지 · 한도 초과 등. 같은 요청을 다시 보내도 같다.
     */
    PROVIDER_REJECTED(false, true),

    /**
     * 수신자가 수신을 거부했다.
     */
    OPTED_OUT(false, false),

    /**
     * 분류하지 못했거나 받았는지 알 수 없다(타임아웃 포함). 중복 발송을 막으려고 다시 보내지도, 넘기지도 않는다.
     */
    UNKNOWN(false, false);

    private final boolean retryable;
    private final boolean fallbackSafe;

    SmsFailureReason(boolean retryable, boolean fallbackSafe) {
        this.retryable = retryable;
        this.fallbackSafe = fallbackSafe;
    }

    public boolean isRetryable() {
        return retryable;
    }

    public boolean isFallbackSafe() {
        return fallbackSafe;
    }
}
