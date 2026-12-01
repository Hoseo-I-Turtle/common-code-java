package com.iturtle.infra.sms.test;

import com.iturtle.infra.sms.SmsFailureReason;
import com.iturtle.infra.sms.SmsMessage;
import com.iturtle.infra.sms.SmsProvider;
import com.iturtle.infra.sms.SmsSendResult;
import com.iturtle.infra.sms.spi.SmsCapabilities;
import com.iturtle.infra.sms.spi.SmsGateway;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 실제로 보내지 않고 로그만 남기는 테스트 업체(iturtle.infra.sms.test-bean=true, 기본). 켜져 있으면 모든 문자가 여기로만 간다 —
 * 실제 업체 빈은 등록되지 않아 설정 실수로 문자가 나가지 않는다.
 * 보낸 것을 메모리에 쌓아 두어 테스트가 확인할 수 있고, 다음 한 통을 실패시킬 수도 있다.
 * <p>
 * 로그에는 번호(가림)와 본문 길이만 남긴다 — 본문에는 인증번호가 들어 있을 수 있다.
 */
public class TestSmsGateway implements SmsGateway {

    private static final Logger log = LoggerFactory.getLogger(TestSmsGateway.class);

    private final SmsCapabilities capabilities;
    private final List<SmsMessage> sent = new CopyOnWriteArrayList<>();
    private final AtomicReference<SmsFailureReason> nextFailure = new AtomicReference<>();

    public TestSmsGateway() {
        this(SmsCapabilities.anywhere());
    }

    public TestSmsGateway(SmsCapabilities capabilities) {
        this.capabilities = capabilities;
    }

    @Override
    public SmsProvider provider() {
        return SmsProvider.TEST;
    }

    @Override
    public SmsCapabilities capabilities() {
        return capabilities;
    }

    @Override
    public SmsSendResult send(SmsMessage message) {
        SmsFailureReason failure = nextFailure.getAndSet(null);

        if (failure != null) {
            log.info("[문자:test] 실패시킨다. {} reason={}", message, failure);

            return SmsSendResult.failed(SmsProvider.TEST, failure);
        }

        sent.add(message);
        log.info("[문자:test] 실제로 보내지 않고 받은 것으로 처리한다. {}", message);

        return SmsSendResult.accepted(SmsProvider.TEST, "test-" + UUID.randomUUID());
    }

    /**
     * 지금까지 받은 문자. 테스트가 확인하는 용도다.
     */
    public List<SmsMessage> sent() {
        return List.copyOf(sent);
    }

    /**
     * 다음 한 통을 이 사유로 실패시킨다.
     */
    public void failNextWith(SmsFailureReason reason) {
        nextFailure.set(reason);
    }

    public void clear() {
        sent.clear();
        nextFailure.set(null);
    }
}
