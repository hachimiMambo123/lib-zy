package com.twd.doccenter.common.constant;

/**
 * 版本状态字典：{@code doc_version.status}。
 *
 * <p>上传初始版本后是草稿；发布（本地审批通过或免审直发）后是已发布；
 * 被驳回置「已驳回」由模块七写入；作废版本在本模块处理。
 */
public final class DocVersionStatus {

    /** 草稿 */
    public static final int DRAFT = 1;

    /** 待审核 */
    public static final int PENDING_APPROVAL = 2;

    /** 已发布 */
    public static final int PUBLISHED = 3;

    /** 已驳回 */
    public static final int REJECTED = 4;

    /** 已作废 */
    public static final int VOIDED = 5;

    /**
     * 状态码对应的业务文案，用于审批意见、操作日志等需要向用户展示状态名的场合。
     *
     * @param status 版本状态码，允许为 null（按未知处理）
     * @return 中文文案；无法识别的取值统一返回「未知」，避免把裸数字暴露给用户
     */
    public static String label(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case DRAFT -> "草稿";
            case PENDING_APPROVAL -> "待审核";
            case PUBLISHED -> "已发布";
            case REJECTED -> "已驳回";
            case VOIDED -> "已作废";
            default -> "未知";
        };
    }

    private DocVersionStatus() {
    }
}
