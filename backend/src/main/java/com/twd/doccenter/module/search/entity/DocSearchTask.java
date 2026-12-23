package com.twd.doccenter.module.search.entity;

import lombok.Data;

/** 每篇文档一个收敛任务；revision 使处理期间的新事件不会被旧任务的完成覆盖。 */
@Data
public class DocSearchTask {
    private Long documentId;
    private Long revision;
    private Integer attempts;
    private String status;
    private String claimToken;
}
