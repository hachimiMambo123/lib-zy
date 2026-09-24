package com.twd.doccenter.module.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.twd.doccenter.module.workflow.entity.WorkflowApprovalTask;
import org.apache.ibatis.annotations.Mapper;

/**
 * 审核任务 mapper（{@code wf_approval_task}）：任务列表与详情见 {@link WorkflowTaskMapper}，
 * 这里只提供基础的单条读写（处理任务时的乐观锁更新）。
 */
@Mapper
public interface WorkflowApprovalTaskMapper extends BaseMapper<WorkflowApprovalTask> {
}
