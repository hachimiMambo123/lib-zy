package com.twd.doccenter.common.api;

import lombok.Getter;

/**
 * 统一响应体 {@code { code, message, data }}。
 *
 * <p>所有 controller 返回值都包一层，异常路径由
 * {@link com.twd.doccenter.common.exception.GlobalExceptionHandler} 统一转换。
 */
@Getter
public class ApiResponse<T> {

    private final int code;
    private final String message;
    private final T data;

    private ApiResponse(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(ResultCode.SUCCESS.getCode(), ResultCode.SUCCESS.getMessage(), data);
    }

    public static <T> ApiResponse<T> success() {
        return success(null);
    }

    public static <T> ApiResponse<T> error(ResultCode resultCode) {
        return error(resultCode.getCode(), resultCode.getMessage());
    }

    public static <T> ApiResponse<T> error(ResultCode resultCode, String message) {
        return error(resultCode.getCode(), message);
    }

    public static <T> ApiResponse<T> error(int code, String message) {
        return new ApiResponse<>(code, message, null);
    }
}
