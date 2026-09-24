package com.twd.doccenter.module.document.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文档分类（{@code doc_category}）：自关联的树，决定文档归档位置、默认版本规则与访问范围。
 *
 * <p>{@code parent_id = 0} 表示根分类；{@code category_code} 全局唯一（唯一索引兜底）。
 * 分类只停用不删除的历史口径与部门一致：删除要先确认无下级分类、无文档归属。
 * 制造资料的两个固定根分类（品号资料 / 工艺资料）属于本期不做的范围，不实现也不预留。
 */
@Data
@TableName("doc_category")
public class DocCategory {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 父分类ID，0表示根分类 */
    private Long parentId;

    /** 分类名称 */
    private String categoryName;

    /** 分类编码，全局唯一 */
    private String categoryCode;

    /** 默认版本号规则ID，空表示不绑定（回落到系统默认规则） */
    private Long versionRuleId;

    /** 分类描述 */
    private String description;

    /** 分类状态：1启用 0停用 */
    private Integer status;

    /** 排序号，越小越靠前 */
    private Integer sortNo;

    /** 创建人ID */
    private Long createdBy;

    /** 创建时间（数据库默认值维护） */
    private LocalDateTime createdAt;

    /** 更新人ID */
    private Long updatedBy;

    /** 更新时间（数据库 ON UPDATE 维护） */
    private LocalDateTime updatedAt;
}
