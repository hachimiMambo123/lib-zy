package com.twd.doccenter.module.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.twd.doccenter.module.workflow.entity.WorkflowApprovalInstance;
import org.apache.ibatis.annotations.Mapper;

/**
 * 审核实例 mapper（{@code wf_approval_instance}）。
 *
 * <p>{@code instance_no} 与 {@code request_id} 都是唯一索引，插入冲突由数据库兜底；
 * {@code version} 是乐观锁字段（实体上标了 {@code @Version}），更新时带上读到的版本号，
 * 影响行数为 0 说明有人先改了。
 */
@Mapper
public interface WorkflowApprovalInstanceMapper extends BaseMapper<WorkflowApprovalInstance> {
}
