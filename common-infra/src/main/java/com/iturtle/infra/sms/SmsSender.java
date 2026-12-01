package com.iturtle.infra.sms;

/**
 * 문자 발송의 유일한 출구(포트). 부르는 쪽은 이 타입만 안다 — 어느 업체로 나가는지는 모른다.
 * <p>
 * 구현은 {@code RoutingSmsSender}(켜져 있을 때)와 {@code DisabledSmsSender}(꺼져 있을 때) 둘이다.
 */
public interface SmsSender {

    /**
     * 문자 한 통을 보내고 결과를 돌려준다.
     * <p>
     * <b>예외를 던지지 않는다.</b> 번호가 잘못됐거나 · 업체가 응답하지 않거나 · 발송이 꺼져 있어도 모두 결과의 사유로 담는다.
     * 부르는 쪽이 트랜잭션 안에 있을 수 있어 예외가 오르면 그쪽 작업까지 되돌아간다.
     * <p>
     * {@link SmsSendResult#isAccepted()} 는 업체가 요청을 받았다는 뜻이지 휴대폰에 닿았다는 뜻이 아니다.
     */
    SmsSendResult send(SmsMessage message);
}
