package com.twd.doccenter.module.dashboard.vo;

import lombok.Data;

/**
 * 各类型文件数量的一列（需求 M02-002，柱状图的一个分类）。
 *
 * <p>分类与线上一致：PDF文档、Word文档、Excel表格、PPT演示、CAD图纸、图片文件；
 * 另补「视频文件」与「其他文件」两类——用户版文档里写的是"PDF、Word、Excel、图片、CAD、PPT、
 * 视频及其他类型文件"，少了"其他"会让 txt、压缩包这类附件在图表里凭空消失
 * （差异记在 {@code docs/页面清单.md}）。
 */
@Data
public class FileTypeCountVo {

    /** 分类名称 */
    private String label;

    /** 该分类下的文件数 */
    private long count;
}
