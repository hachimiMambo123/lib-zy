package com.twd.doccenter.module.document.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文档标签（{@code doc_tag}）：用颜色区分重点、受控、外来、作废待清理等类型。
 *
 * <p>标签名全局唯一；删除标签前要确认没有文档还在用它（需求 M05-017）。
 *
 * <p>线上「新增标签」抽屉里还有「标签编码」一项，但结构定义（{@code doc_center.sql}）里
 * {@code doc_tag} 没有对应列，按"结构以结构定义为准"不实现该字段。
 */
@Data
@TableName("doc_tag")
public class DocTag {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 标签名称，全局唯一 */
    private String tagName;

    /** 标签颜色值，可存十六进制或主题色名称 */
    private String color;

    /** 创建人ID */
    private Long createdBy;

    /** 创建时间（数据库默认值维护） */
    private LocalDateTime createdAt;

    /** 更新人ID */
    private Long updatedBy;

    /** 更新时间（数据库 ON UPDATE 维护） */
    private LocalDateTime updatedAt;
}
