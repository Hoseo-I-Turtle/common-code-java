package com.iturtle.infra.sms.core;

import com.iturtle.core.exception.InvalidConfigurationException;
import com.iturtle.core.strategy.StrategyRegistry;
import com.iturtle.infra.sms.SmsFailureReason;
import com.iturtle.infra.sms.SmsMessage;
import com.iturtle.infra.sms.SmsSendResult;
import com.iturtle.infra.sms.SmsSender;
import com.iturtle.infra.sms.SmsProperties;
import com.iturtle.infra.sms.SmsProvider;
import com.iturtle.infra.sms.spi.SmsGateway;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 받는 번호의 국가로 업체를 골라 보낸다.
 * <ol>
 *   <li>허용한 국가가 아니면 보내지 않는다.</li>
 *   <li>그 국가의 규칙(없으면 기본 규칙)에서 업체 목록을 얻어, 그 국가를 지원하는 업체만 남긴다.</li>
 *   <li>앞에서부터 보낸다. 접수되면 끝이다.</li>
 *   <li>접수되지 않았고, 폴백이 켜져 있고, 업체가 <b>받지 않았음이 확실한</b> 실패({@code fallbackSafe})면 다음 업체로 넘긴다.
 *       받았는지 알 수 없는 실패(타임아웃)는 넘기지 않는다 — 같은 문자가 두 번 간다.</li>
 * </ol>
 * 규칙에 적힌 업체가 등록돼 있지 않으면 기동에서 막는다. 오타를 운영 중에 발견하지 않기 위해서다.
 */
public class RoutingSmsSender implements SmsSender {

    private static final Logger log = LoggerFactory.getLogger(RoutingSmsSender.class);

    private final SmsRoutingPolicy policy;
    private final StrategyRegistry<SmsProvider, SmsGateway> registry;
    private final Set<SmsProvider> registered;
    private final boolean fallbackEnabled;

    /**
     * @throws InvalidConfigurationException 업체 이름이 겹치거나, routes 가 비었거나, routes 에 없는 업체가 적혔을 때
     */
    public RoutingSmsSender(SmsProperties properties, List<SmsGateway> gateways) {
        this.policy = new SmsRoutingPolicy(properties);
        this.registry = new StrategyRegistry<>(gateways);
        this.registered = gateways.stream().map(SmsGateway::provider).collect(Collectors.toUnmodifiableSet());
        this.fallbackEnabled = properties.fallbackEnabled();

        validateRoutes();
    }

    @Override
    public SmsSendResult send(SmsMessage message) {
        if (message == null) {
            return SmsSendResult.failed(null, SmsFailureReason.INVALID_NUMBER);
        }

        String regionCode = message.to().regionCode();

        if (!policy.isAllowed(regionCode)) {
            log.info("[문자] 허용하지 않은 국가라 보내지 않는다. region={}", regionCode);

            return SmsSendResult.skipped(SmsFailureReason.COUNTRY_NOT_ALLOWED);
        }

        List<SmsGateway> candidates = candidatesFor(regionCode);

        if (candidates.isEmpty()) {
            log.warn("[문자] 보낼 수 있는 업체가 없다. region={}", regionCode);

            return SmsSendResult.skipped(SmsFailureReason.PROVIDER_NOT_CONFIGURED);
        }

        SmsSendResult last = null;

        for (SmsGateway gateway : candidates) {
            last = sendSafely(gateway, message);

            if (last.isAccepted()) {
                return last;
            }

            if (!fallbackEnabled || !last.reason().isFallbackSafe()) {
                return last;
            }

            log.warn("[문자] 업체가 받지 않아 다음 업체로 넘긴다. gateway={}, reason={}", gateway.provider(), last.reason());
        }

        return last;
    }

    private List<SmsGateway> candidatesFor(String regionCode) {
        return policy.providersFor(regionCode).stream()
                .map(registry::find)
                .flatMap(Optional::stream)
                .filter(gateway -> gateway.capabilities().supports(regionCode))
                .toList();
    }

    /**
     * 업체 구현이 계약을 어기고 예외를 던져도 밖으로 내보내지 않는다. 받았는지 알 수 없으므로 UNKNOWN 이다.
     */
    private SmsSendResult sendSafely(SmsGateway gateway, SmsMessage message) {
        try {
            SmsSendResult result = gateway.send(message);

            if (result == null) {
                log.error("[문자] 업체가 결과를 돌려주지 않았다. gateway={}", gateway.provider());

                return SmsSendResult.failed(gateway.provider(), SmsFailureReason.UNKNOWN);
            }

            return result;
        } catch (RuntimeException e) {
            log.error("[문자] 업체가 예외를 던졌다. gateway={}, type={}", gateway.provider(), e.getClass().getSimpleName());

            return SmsSendResult.failed(gateway.provider(), SmsFailureReason.UNKNOWN);
        }
    }

    private void validateRoutes() {
        Set<SmsProvider> referenced = policy.referencedProviders();

        if (referenced.isEmpty()) {
            throw new InvalidConfigurationException(
                    "iturtle.infra.sms.enabled=true 이지만 iturtle.infra.sms.routes 가 비어 있습니다. 예: iturtle.infra.sms.routes.default=aligo");
        }

        for (SmsProvider provider : referenced) {
            if (registry.find(provider).isEmpty()) {
                throw new InvalidConfigurationException(
                        "iturtle.infra.sms.routes 에 적힌 문자 업체 '" + provider + "' 가 등록돼 있지 않습니다. 등록된 업체=" + registered);
            }
        }
    }
}
