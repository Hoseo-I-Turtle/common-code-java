package com.iturtle.infra.sms;

import lombok.Builder;
import com.iturtle.infra.sms.phone.PhoneNumber;

/**
 * 보낼 문자 한 통. 본문은 이미 완성된 문자열이다 — 무슨 문장을 보낼지는 부르는 쪽이 정한다.
 *
 * @param to   받는 사람. 국가가 판별된 번호라 어느 업체로 보낼지 정할 수 있다
 * @param body 본문
 */
@Builder
public record SmsMessage(PhoneNumber to, String body) {

    public SmsMessage {
        if (to == null) {
            throw new IllegalArgumentException("받는 번호가 없습니다.");
        }

        if (body == null || body.isBlank()) {
            throw new IllegalArgumentException("문자 본문이 비어 있습니다.");
        }
    }

    /**
     * 본문에는 인증번호 같은 값이 들어 있을 수 있어 길이만 남긴다. 로그에 이 객체를 찍어도 새지 않는다.
     */
    @Override
    public String toString() {
        return "SmsMessage[to=" + to + ", bodyLength=" + body.length() + "]";
    }
}
