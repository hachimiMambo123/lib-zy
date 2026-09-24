package com.twd.doccenter.module.document.dto;

import com.twd.doccenter.common.constant.AccessPolicy;
import com.twd.doccenter.common.constant.ConfidentialityLevel;
import com.twd.doccenter.common.constant.ControlLevel;
import com.twd.doccenter.common.constant.SourceType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 新增 / 编辑文档（需求 M05-002、M05-004）。
 *
 * <p>字段与线上「新增文档」抽屉一一对应：文档编号、文档名称、图号、分类、负责人、版本规则、
 * 标签、所属部门、父级文档、访问策略、密级、管控级别、来源类型、关键词、描述。
 *
 * <p>文档编号创建后不可修改（历史日志与外部系统都按它引用），编辑接口忽略这个字段；
 * 状态不在这里改（走发布 / 归档 / 作废 / 重新启用各自的入口）。
 */
@Data
public class DocumentSaveRequest {

    /** 文档编号，全局唯一，创建后不可修改 */
    @NotBlank(message = "请输入文档编号")
    @Size(max = 128, message = "文档编号不能超过 128 个字符")
    private String docNo;

    /** 文档名称 */
    @NotBlank(message = "请输入文档名称")
    @Size(max = 255, message = "文档名称不能超过 255 个字符")
    private String docName;

    /** 图号 */
    @Size(max = 128, message = "图号不能超过 128 个字符")
    private String drawingNo;

    /** 文档分类ID */
    @NotNull(message = "请选择分类")
    private Long categoryId;

    /** 归属部门ID */
    private Long deptId;

    /** 负责人用户ID */
    private Long ownerUserId;

    /** 文档级版本号规则ID，空表示继承分类规则 */
    private Long versionRuleId;

    /** 标签ID集合（整表覆盖） */
    private List<Long> tagIds;

    /** 父级文档ID，仅用于资料关联 */
    private Long parentDocumentId;

    /** 访问策略：1公开 2继承分类 3自定义 */
    private Integer accessPolicy;

    /** 密级：1普通 2内部 3受限 4机密 */
    private Integer confidentialityLevel;

    /** 受控级别：1非受控 2受控 */
    private Integer controlLevel;

    /** 来源类型：1内部文件 2外来文件 */
    private Integer sourceType;

    /** 关键词 */
    @Size(max = 500, message = "关键词不能超过 500 个字符")
    private String keywords;

    /** 描述 */
    @Size(max = 1000, message = "描述不能超过 1000 个字符")
    private String description;

    /** 生效时间 */
    private LocalDateTime effectiveDate;

    /** 失效时间 */
    private LocalDateTime expiryDate;

    /** 访问策略兜底：不传按继承分类处理（与表结构默认值一致） */
    public Integer accessPolicyOrDefault() {
        return accessPolicy == null ? AccessPolicy.INHERIT_CATEGORY : accessPolicy;
    }

    /** 密级兜底：不传按普通处理 */
    public Integer confidentialityLevelOrDefault() {
        return confidentialityLevel == null ? ConfidentialityLevel.NORMAL : confidentialityLevel;
    }

    /** 受控级别兜底：不传按非受控处理 */
    public Integer controlLevelOrDefault() {
        return controlLevel == null ? ControlLevel.UNCONTROLLED : controlLevel;
    }

    /** 来源类型兜底：不传按内部文件处理 */
    public Integer sourceTypeOrDefault() {
        return sourceType == null ? SourceType.INTERNAL : sourceType;
    }
}
