package com.twd.doccenter.module.document.vo;

import lombok.Data;

/**
 * 权限规则的目标候选项（「新增权限规则」抽屉里的「目标选择」下拉用）。
 *
 * <p>目标类型为分类时取分类（名称 + 编码），为文档时取文档（名称 + 文档编号）。
 * 由文档模块自己提供，避免要求配权限的人同时具备 {@code doc:category:view} 等权限。
 */
@Data
public class PermissionTargetVo {

    /** 目标ID，分类ID或文档ID */
    private Long id;

    /** 目标名称：分类名称或文档名称 */
    private String name;

    /** 目标编码：分类编码或文档编号 */
    private String code;
}
