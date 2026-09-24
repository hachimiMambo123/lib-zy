package com.twd.doccenter.common.constant;

/**
 * 访问结果字典：{@code doc_access_log.result_status}。
 *
 * <p>取值与 {@link OperResult} 相同但表不同，单独放一处，避免在业务代码里裸写 0 / 1
 * 或把操作日志的常量用到访问日志上。
 */
public final class AccessResult {

    /** 访问成功 */
    public static final int SUCCESS = 1;

    /** 访问失败 */
    public static final int FAILURE = 0;

    private AccessResult() {
    }
}
