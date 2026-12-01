package com.iturtle.infra.sms;

/**
 * 문자 업체. 설정(iturtle.infra.sms.routes · providers.&lt;업체&gt;)에는 소문자로 적어도 된다(aligo → ALIGO).
 * 새 업체를 붙이면 여기에 더하고 {@code SmsGateway} 를 구현한다.
 */
public enum SmsProvider {

    /**
     * 알리고(apis.aligo.in). 국내 번호만 보낸다.
     */
    ALIGO,

    /**
     * 솔라피(api.solapi.com). 국내 번호만 보낸다. 개인 계정으로도 API 키를 받을 수 있다.
     */
    SOLAPI,

    /**
     * 실제로 보내지 않고 로그만 남기는 테스트 업체(test-bean=true).
     */
    TEST
}
