package com.iturtle.infra.sms.core;

import com.iturtle.infra.sms.spi.SmsGateway;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 등록된 업체를 이름으로 찾는다. 같은 이름이 둘이면 어느 쪽이 쓰일지 알 수 없어 기동에서 막는다.
 */
public class SmsGatewayRegistry {

    private final Map<String, SmsGateway> gateways;

    public SmsGatewayRegistry(List<SmsGateway> gateways) {
        Map<String, SmsGateway> byId = new LinkedHashMap<>();

        for (SmsGateway gateway : gateways) {
            SmsGateway previous = byId.put(gateway.id(), gateway);

            if (previous != null) {
                throw new IllegalStateException("같은 이름의 문자 업체가 둘 이상 등록돼 있습니다. id=" + gateway.id());
            }
        }

        this.gateways = Map.copyOf(byId);
    }

    public Optional<SmsGateway> find(String id) {
        return Optional.ofNullable(gateways.get(id));
    }

    public Set<String> ids() {
        return gateways.keySet();
    }
}
