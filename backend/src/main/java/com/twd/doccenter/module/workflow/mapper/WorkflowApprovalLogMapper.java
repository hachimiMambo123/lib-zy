package com.twd.doccenter.module.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.twd.doccenter.module.workflow.entity.WorkflowApprovalLog;
import com.twd.doccenter.module.workflow.vo.ApprovalFlowNodeVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 审核动作日志 mapper（{@code wf_approval_log}）。
 *
 * <p>日志表<b>只插入</b>，不提供更新与删除方法——除 BaseMapper 的基本能力外只多一个查询：
 * 按业务对象（业务类型 + 版本ID）取流转节点，供文档详情「审批流程」页签展示。
 * 一个版本可能有多张业务单（被驳回后重新提交会新建实例、也可能新建业务单），
 * 因此按业务类型 + 版本ID 关联取全部日志，保证页签里看到的是这个版本的完整流转历史。
 */
@Mapper
public interface WorkflowApprovalLogMapper extends BaseMapper<WorkflowApprovalLog> {

    /** 某个版本的流转节点（按时间倒序） */
    List<ApprovalFlowNodeVo> selectFlowNodes(@Param("businessType") String businessType,
                                             @Param("versionId") Long versionId);
}
