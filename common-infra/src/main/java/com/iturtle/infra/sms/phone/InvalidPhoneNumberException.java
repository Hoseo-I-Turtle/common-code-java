package com.iturtle.infra.sms.phone;

import com.iturtle.core.exception.BusinessException;
import com.iturtle.core.exception.CommonErrorCode;

/**
 * 번호를 해석하지 못했거나 유효한 번호가 아니다.
 * 잡지 않으면 잘못된 입력(CommonErrorCode.INVALID_INPUT, 400)으로 응답한다. 메시지는 로그에만 남고 입력한 번호를 담지 않는다.
 */
public class InvalidPhoneNumberException extends BusinessException {

    public InvalidPhoneNumberException(String message) {
        super(CommonErrorCode.INVALID_INPUT, message);
    }

    public InvalidPhoneNumberException(String message, Throwable cause) {
        super(CommonErrorCode.INVALID_INPUT, message, cause);
    }
}
