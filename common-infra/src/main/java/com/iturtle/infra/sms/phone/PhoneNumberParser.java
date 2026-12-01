package com.iturtle.infra.sms.phone;

import com.google.i18n.phonenumbers.NumberParseException;
import com.google.i18n.phonenumbers.PhoneNumberUtil;
import com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberFormat;
import com.google.i18n.phonenumbers.Phonenumber;

/**
 * 입력한 번호를 E.164 로 정규화하고 국가를 판별한다.
 * <p>
 * {@code +} 로 시작하면 국가번호를 그대로 믿고, 아니면 {@code defaultRegion} 의 번호로 해석한다.
 * 그래서 국내 번호({@code 01012345678})는 {@code KR} 을 기본으로 주면 {@code +821012345678} 이 된다.
 */
public final class PhoneNumberParser {

    private final PhoneNumberUtil phoneNumberUtil = PhoneNumberUtil.getInstance();

    /**
     * @param raw           입력한 번호. 하이픈 · 공백이 있어도 된다
     * @param defaultRegion 국가번호가 없는 입력을 해석할 국가(예: {@code KR}). 입력이 항상 {@code +} 로 시작하면 null 이어도 된다
     * @throws InvalidPhoneNumberException 번호를 해석하지 못했거나 그 국가에서 유효한 번호가 아닐 때
     */
    public PhoneNumber parse(String raw, String defaultRegion) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidPhoneNumberException("전화번호가 비어 있습니다.");
        }

        Phonenumber.PhoneNumber parsed;

        try {
            parsed = phoneNumberUtil.parse(raw.strip(), defaultRegion);
        } catch (NumberParseException e) {
            throw new InvalidPhoneNumberException("전화번호를 해석하지 못했습니다. reason=" + e.getErrorType(), e);
        }

        if (!phoneNumberUtil.isValidNumber(parsed)) {
            throw new InvalidPhoneNumberException("유효한 전화번호가 아닙니다.");
        }

        String regionCode = phoneNumberUtil.getRegionCodeForNumber(parsed);

        if (regionCode == null) {
            throw new InvalidPhoneNumberException("국가를 판별할 수 없는 전화번호입니다.");
        }

        String e164 = phoneNumberUtil.format(parsed, PhoneNumberFormat.E164);

        return PhoneNumber.builder()
                .e164(e164)
                .regionCode(regionCode)
                .callingCode(parsed.getCountryCode())
                .build();
    }
}
