package com.twd.doccenter.common.api;

/**
 * 统一响应码。
 *
 * <p>取值与 HTTP 状态语义一一对齐，不另立一套业务编号：前端拦截器按 HTTP 状态处理 401/403，
 * 响应体里的 code 与之一致，避免两处口径不一致。
 */
public enum ResultCode {

    /** 操作成功 */
    SUCCESS(200, "操作成功"),
    /** 参数校验不通过 */
    BAD_REQUEST(400, "请求参数不正确"),
    /** 未登录或登录态已失效 */
    UNAUTHORIZED(401, "登录状态已失效，请重新登录"),
    /** 已登录但没有该操作的权限 */
    FORBIDDEN(403, "没有该操作的权限"),
    /** 目标资源不存在 */
    NOT_FOUND(404, "请求的资源不存在"),
    /** 唯一约束冲突、乐观锁冲突等并发问题 */
    CONFLICT(409, "数据已存在或已被他人修改，请刷新后重试"),
    /** 服务端未预期异常 */
    INTERNAL_ERROR(500, "系统繁忙，请稍后重试");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
