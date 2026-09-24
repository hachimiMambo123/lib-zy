package com.twd.doccenter.module.document.dto;

import com.twd.doccenter.common.constant.PermissionSubjectType;
import com.twd.doccenter.common.constant.PermissionTargetType;
import com.twd.doccenter.common.constant.YesNo;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 添加 / 编辑权限规则（需求 M06-003 ~ M06-006）。
 *
 * <p>与线上「新增权限规则」抽屉一一对应：目标类型、目标选择、主体类型、主体选择、七个动作开关。
 * 分类管理页的「添加权限」把目标固定为当前分类（用路径里的分类ID），请求体里的目标字段被忽略；
 * 独立的「权限规则」页允许自己选目标，因此这两个字段在那里才会被读取。
 */
@Data
public class PermissionRuleSaveRequest {

    /** 目标类型：1分类 2文档（仅集中维护页使用；分类管理页由路径决定） */
    @Min(value = PermissionTargetType.CATEGORY, message = "目标类型不正确")
    @Max(value = PermissionTargetType.DOCUMENT, message = "目标类型不正确")
    private Integer targetType;

    /** 目标ID：分类ID或文档ID（仅集中维护页使用） */
    private Long targetId;

    /** 主体类型：1角色 2部门 3用户 */
    @NotNull(message = "请选择主体类型")
    @Min(value = PermissionSubjectType.ROLE, message = "主体类型不正确")
    @Max(value = PermissionSubjectType.USER, message = "主体类型不正确")
    private Integer subjectType;

    /** 主体ID */
    @NotNull(message = "请选择主体")
    private Long subjectId;

    /** 是否可查看：1是 0否，不传按是处理（与线上默认打开一致） */
    private Integer canView;

    /** 是否可下载：1是 0否 */
    private Integer canDownload;

    /** 是否可上传新版本：1是 0否 */
    private Integer canUploadVersion;

    /** 是否可编辑文档元数据：1是 0否 */
    private Integer canEditMeta;

    /** 是否可发布：1是 0否 */
    private Integer canPublish;

    /** 是否可审核：1是 0否 */
    private Integer canApprove;

    /** 是否可作废/归档：1是 0否 */
    private Integer canVoid;

    /** 查看兜底：不传视为是（线上弹窗默认打开） */
    public Integer viewOrDefault() {
        return canView == null ? YesNo.YES : canView;
    }

    public Integer downloadOrDefault() {
        return canDownload == null ? YesNo.NO : canDownload;
    }

    public Integer uploadVersionOrDefault() {
        return canUploadVersion == null ? YesNo.NO : canUploadVersion;
    }

    public Integer editMetaOrDefault() {
        return canEditMeta == null ? YesNo.NO : canEditMeta;
    }

    public Integer publishOrDefault() {
        return canPublish == null ? YesNo.NO : canPublish;
    }

    public Integer approveOrDefault() {
        return canApprove == null ? YesNo.NO : canApprove;
    }

    public Integer voidOrDefault() {
        return canVoid == null ? YesNo.NO : canVoid;
    }
}
