package com.twd.doccenter.module.dashboard.vo;

import lombok.Data;

/**
 * 操作类型分布的一段（需求 M02-004，环形图的一个分类）。
 *
 * <p>六个分类与线上一致：新增文档、编辑修改、删除操作、审批处理、下载导出、其他操作；
 * 取数口径是**当日操作日志**按业务类型归入这六类，因此环形图的合计与「今日操作流水」卡片一致
 * （线上也是这个口径：今日 2 次操作全部落在「其他操作」上，显示 2次（100%））。
 */
@Data
public class OperationTypeCountVo {

    /** 分类名称 */
    private String label;

    /** 该分类下的操作次数 */
    private long count;
}
