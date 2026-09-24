package com.twd.doccenter.module.document.vo;

import lombok.Data;

/**
 * 当前登录用户对某份文档的可用动作（服务端算出来的，前端只用来控制按钮显隐）。
 *
 * <p>判定顺序：系统超管全开 → 不在数据范围内一律不可见 → 访问策略与权限规则决定各动作。
 * **前端隐藏只是体验**：每个动作在服务端还会再校验一次（AGENTS.md 第 7 节）。
 */
@Data
public class DocumentAccessVo {

    /** 可否查看详情 */
    private Boolean canView;

    /** 可否预览 */
    private Boolean canPreview;

    /** 可否下载 */
    private Boolean canDownload;

    /** 可否上传新版本 */
    private Boolean canUploadVersion;

    /** 可否编辑元数据 */
    private Boolean canEditMeta;

    /** 可否发布版本 */
    private Boolean canPublish;

    /** 可否审核 */
    private Boolean canApprove;

    /** 可否作废 / 归档 / 重新启用 */
    private Boolean canVoid;

    /** 可否删除文档 */
    private Boolean canDelete;
}
