package com.iturtle.infra.sms.core;

import com.iturtle.infra.sms.SmsFailureReason;
import com.iturtle.infra.sms.SmsMessage;
import com.iturtle.infra.sms.SmsSendResult;
import com.iturtle.infra.sms.SmsSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 발송이 꺼져 있을 때의 구현(iturtle.infra.sms.enabled=false). 아무것도 보내지 않고 {@code SMS_DISABLED} 로 건너뛴다.
 * 업체 키가 없는 로컬 · 테스트에서 기동을 막지 않기 위해서다.
 */
public class DisabledSmsSender implements SmsSender {

    private static final Logger log = LoggerFactory.getLogger(DisabledSmsSender.class);

    @Override
    public SmsSendResult send(SmsMessage message) {
        log.debug("[문자] 발송이 꺼져 있어 보내지 않는다. {}", message);

        return SmsSendResult.skipped(SmsFailureReason.SMS_DISABLED);
    }
}
