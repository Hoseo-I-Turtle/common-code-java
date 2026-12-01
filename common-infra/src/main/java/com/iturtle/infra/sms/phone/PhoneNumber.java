package com.iturtle.infra.sms.phone;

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

    private static final String MASK = "****";
    private static final int VISIBLE_HEAD = 3;
    private static final int VISIBLE_TAIL = 4;

    /**
     * 앞 세 글자와 끝 네 자리만 남긴다. 예: {@code +82****5678}
     */
    public String masked() {
        if (e164.length() <= VISIBLE_HEAD + VISIBLE_TAIL) {
            return MASK;
        }

        String head = e164.substring(0, VISIBLE_HEAD);
        String tail = e164.substring(e164.length() - VISIBLE_TAIL);

        return head + MASK + tail;
    }

    /**
     * 로그에 이 객체를 찍어도 번호가 새지 않게 가린다.
     */
    @Override
    public String toString() {
        return masked();
    }
}
