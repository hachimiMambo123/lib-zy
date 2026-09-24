package com.twd.doccenter.module.document.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文档标签：标签管理页的列表行，也是详情里已绑定标签的结构。
 */
@Data
public class TagVo {

    /** 标签ID */
    private Long id;

    /** 标签名称 */
    private String tagName;

    /** 标签颜色值，如 #f56c6c 或主题色名 */
    private String color;

    /** 备注 */
    private String remark;

    /** 已绑定该标签的文档数量（删除前提示用） */
    private Integer documentCount;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
