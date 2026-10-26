package com.twd.doccenter.module.dashboard.vo;

import lombok.Data;

/**
 * 各类型文件数量的一列（需求 M02-002，柱状图的一个分类）。
 *
 * <p>分类：PDF文档、Word文档、Excel表格、PPT演示、CAD图纸、图片文件、视频文件、其他文件。
 * 前六类覆盖常用办公与图纸文件，后两类保证 txt、压缩包等附件也能归入图表。
 */
@Data
public class FileTypeCountVo {

    /** 分类名称 */
    private String label;

    /** 该分类下的文件数 */
    private long count;
}
