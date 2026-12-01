package com.iturtle.infra.sms;

import lombok.Builder;
/**
 * 발송 결과. 어느 업체의 타입도 담지 않는다 — 업체가 바뀌어도 부르는 쪽 코드는 그대로다.
 *
 * @param outcome           접수 · 실패 · 건너뜀
 * @param gatewayId         처리한 업체의 이름({@code SmsGateway#id()}). 업체까지 가지 못했으면 {@value #NO_GATEWAY}
 * @param providerMessageId 업체가 준 메시지 번호. 접수됐을 때만 있다
 * @param reason            접수되지 않았을 때의 사유
 */
@Builder
public record SmsSendResult(
        Outcome outcome,
        String gatewayId,
        String providerMessageId,
        SmsFailureReason reason
) {

    public static final String NO_GATEWAY = "none";

    public enum Outcome {

        /**
         * 업체가 받았다. 휴대폰에 닿았다는 뜻은 아니다.
         */
        ACCEPTED,

        /**
         * 업체에 보냈으나 접수되지 않았다.
         */
        FAILED,

        /**
         * 업체에 보내지 않았다. 꺼져 있거나 허용하지 않은 국가다.
         */
        SKIPPED
    }

    public static SmsSendResult accepted(String gatewayId, String providerMessageId) {
        return SmsSendResult.builder()
                .outcome(Outcome.ACCEPTED)
                .gatewayId(gatewayId)
                .providerMessageId(providerMessageId)
                .reason(null)
                .build();
    }

    public static SmsSendResult failed(String gatewayId, SmsFailureReason reason) {
        return SmsSendResult.builder()
                .outcome(Outcome.FAILED)
                .gatewayId(gatewayId)
                .providerMessageId(null)
                .reason(reason)
                .build();
    }

    public static SmsSendResult skipped(SmsFailureReason reason) {
        return SmsSendResult.builder()
                .outcome(Outcome.SKIPPED)
                .gatewayId(NO_GATEWAY)
                .providerMessageId(null)
                .reason(reason)
                .build();
    }

    public boolean isAccepted() {
        return outcome == Outcome.ACCEPTED;
    }
}
