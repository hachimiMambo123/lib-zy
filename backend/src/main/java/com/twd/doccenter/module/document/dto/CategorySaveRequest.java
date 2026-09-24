package com.twd.doccenter.module.document.dto;

import com.twd.doccenter.common.constant.EnableStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新增 / 编辑分类（需求 M04-002、M04-003）。
 *
 * <p>字段与线上「新增分类 / 编辑分类」弹窗一一对应：上级分类（只读）、分类名称、分类编码、
 * 版本规则、排序、状态。上级分类只在新增时由「新增子类」决定，编辑时不改（与线上一致）。
 */
@Data
public class CategorySaveRequest {

    /** 父分类ID，0或不传表示根分类；编辑时不参与（上级分类不可改） */
    private Long parentId;

    /** 分类名称 */
    @NotBlank(message = "请输入分类名称")
    @Size(max = 128, message = "分类名称不能超过 128 个字符")
    private String categoryName;

    /** 分类编码，全局唯一 */
    @NotBlank(message = "请输入分类编码")
    @Size(max = 64, message = "分类编码不能超过 64 个字符")
    @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "分类编码只能包含字母、数字、下划线和中划线")
    private String categoryCode;

    /** 默认版本号规则ID，不选表示不绑定 */
    private Long versionRuleId;

    /** 排序号，越小越靠前 */
    private Integer sortNo;

    /** 状态：1启用 0停用，不传按启用处理 */
    private Integer status;

    /** 状态取值兜底：不传视为启用 */
    public Integer statusOrDefault() {
        return status == null ? EnableStatus.ENABLED : status;
    }
}
