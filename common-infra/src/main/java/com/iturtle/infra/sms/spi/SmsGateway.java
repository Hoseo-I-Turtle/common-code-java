package com.iturtle.infra.sms.spi;

import com.iturtle.core.strategy.Strategy;
import com.iturtle.infra.sms.SmsMessage;
import com.iturtle.infra.sms.SmsProvider;
import com.iturtle.infra.sms.SmsSendResult;

/**
 * 문자 업체(대행사) 하나. 새 업체를 붙일 때 구현하는 단 하나의 계약이다.
 * <p>
 * 업체의 SDK · 인증 · 오류 코드는 구현체 안에서 끝낸다. 밖으로 나오는 것은 {@link SmsSendResult} 뿐이라
 * 업체를 바꿔도 부르는 쪽 코드는 그대로다. 구현체는 {@code com.iturtle.infra.sms.<업체>} 아래에 둔다.
 */
public interface SmsGateway extends Strategy<SmsProvider> {

    /**
     * 이 구현이 맡은 업체. 설정(iturtle.infra.sms.routes)과 결과에 쓰고, 업체마다 하나만 등록된다.
     */
    SmsProvider provider();

    /**
     * 업체로 찾는다({@code StrategyRegistry}).
     */
    @Override
    default SmsProvider key() {
        return provider();
    }

    /**
     * 이 업체가 보낼 수 있는 곳. 라우터가 후보를 거를 때 쓴다.
     */
    SmsCapabilities capabilities();

    /**
     * 한 통을 보내고 업체가 접수했는지를 돌려준다.
     * <p>
     * <b>예외를 던지지 않는다.</b> SDK · HTTP 예외는 여기서 잡아 {@code SmsFailureReason} 으로 바꾼다.
     * 받았는지 알 수 없는 실패(타임아웃)는 {@code UNKNOWN} 으로 돌려준다 — 다시 보내면 문자가 두 번 갈 수 있다.
     * 끝나는 시간도 이 구현체의 타임아웃으로 보장한다.
     * <p>
     * 로그에 번호 · 본문을 그대로 남기지 않는다.
     */
    SmsSendResult send(SmsMessage message);
}
