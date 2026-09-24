package com.twd.doccenter.module.document.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 文档台账列表行（对应线上列表列：状态、编号、名称、图号、父级文档、直接子级、分类、
 * 所属部门、负责人、访问策略、版本、扩展字段、更新时间）。
 *
 * <p>{@code extValues} 是"字段名: 值"的汇总；线上是把可搜索的扩展字段摊成动态列，
 * 本项目按一列汇总展示（口径见 {@code docs/页面清单.md}）。
 */
@Data
public class DocumentVo {

    /** 文档ID */
    private Long id;

    /** 文档编号 */
    private String docNo;

    /** 文档名称 */
    private String docName;

    /** 图号 */
    private String drawingNo;

    /** 父级文档ID */
    private Long parentDocumentId;

    /** 父级文档名称 */
    private String parentDocName;

    /** 直接子级数量 */
    private Integer childCount;

    /** 分类ID */
    private Long categoryId;

    /** 分类名称 */
    private String categoryName;

    /** 归属部门ID */
    private Long deptId;

    /** 归属部门名称 */
    private String deptName;

    /** 负责人用户ID */
    private Long ownerUserId;

    /** 负责人姓名 */
    private String ownerName;

    /** 访问策略：1公开 2继承分类 3自定义 */
    private Integer accessPolicy;

    /** 密级：1普通 2内部 3受限 4机密 */
    private Integer confidentialityLevel;

    /** 受控级别：1非受控 2受控 */
    private Integer controlLevel;

    /** 文档状态：1草稿 2待审核 3已发布 4已作废 5已归档 */
    private Integer status;

    /** 当前版本号 */
    private String latestVersionNo;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;

    /** 扩展字段值汇总（"字段名: 值"），未录入的字段不出现 */
    private List<String> extValues;
}
