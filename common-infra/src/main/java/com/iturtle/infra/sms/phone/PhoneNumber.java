package com.iturtle.infra.sms.phone;

import com.iturtle.core.util.MaskingUtils;
import lombok.Builder;

/**
 * 국제 표준(E.164) 형식으로 정규화한 전화번호. 국가가 판별돼 있어 어느 업체로 보낼지 고르는 데 쓴다.
 *
 * @param e164        예: {@code +821012345678}
 * @param regionCode  국가(ISO 3166-1 alpha-2). 예: {@code KR}
 * @param callingCode 국가번호. 예: {@code 82}
 */
@Builder
public record PhoneNumber(String e164, String regionCode, int callingCode) {

    /**
     * 끝 네 자리만 남긴다. 예: {@code +********5678}
     */
    public String masked() {
        return MaskingUtils.phone(e164);
    }

    /**
     * 국가번호를 빼고 앞에 0 을 붙인 국내 표기. 국내 업체(알리고 · 솔라피)가 받는 형식이다. 예: {@code 01012345678}
     */
    public String domestic() {
        return "0" + e164.substring(("+" + callingCode).length());
    }

    /**
     * 로그에 이 객체를 찍어도 번호가 새지 않게 가린다.
     */
    @Override
    public String toString() {
        return masked();
    }
}
