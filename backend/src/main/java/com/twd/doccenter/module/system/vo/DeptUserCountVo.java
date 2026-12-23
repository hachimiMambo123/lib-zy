package com.twd.doccenter.module.system.vo;

import lombok.Data;

/** 部门直接归属用户数统计结果 */
@Data
public class DeptUserCountVo {

    private Long deptId;
    private Long userCount;
}
