package com.twd.doccenter.common.exception;

import com.twd.doccenter.common.api.ResultCode;
import lombok.Getter;

/**
 * 业务异常。service 层用它表达"能说清原因、需要让用户看到"的失败，
 * 由 {@link GlobalExceptionHandler} 转成统一响应体。
 *
 * <p>参数校验失败、权限不足、并发冲突等场景各模块应抛出带明确文案的本异常，
 * 不要用 {@code RuntimeException} 顶替（会被当成 500 处理）。
 */
@Getter
public class BizException extends RuntimeException {

    private final int code;

    public BizException(String message) {
        this(ResultCode.BAD_REQUEST, message);
    }

    public BizException(ResultCode resultCode) {
        this(resultCode, resultCode.getMessage());
    }

    public BizException(ResultCode resultCode, String message) {
        super(message);
        this.code = resultCode.getCode();
    }
}
