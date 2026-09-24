package com.twd.doccenter.module.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.twd.doccenter.module.document.dto.DocumentAccessFilter;
import com.twd.doccenter.module.workflow.dto.WorkflowTaskQuery;
import com.twd.doccenter.module.workflow.entity.WorkflowApprovalTask;
import com.twd.doccenter.module.workflow.vo.WorkflowTaskDetailVo;
import com.twd.doccenter.module.workflow.vo.WorkflowTaskVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 审核任务 mapper：审批任务列表与任务详情。
 *
 * <p>"当前用户相关"的任务在 SQL 里过滤（分页必须在 SQL 里做），三段是"或"的关系：
 * <ol>
 *   <li>我发起的（{@code br.created_by = 我}）——申请人要能看自己提交的单子走到哪了；</li>
 *   <li>我处理过的（{@code t.approver_user_id = 我}）——处理完还能回看结论与意见；</li>
 *   <li>轮到我处理的（待处理 + 文档在我数据范围内可查看 + 我对该文档有"审核"动作）。</li>
 * </ol>
 * 可见性那一段直接复用文档模块的 {@code DocDocumentMapper.visibilityFilter}
 * （跨命名空间 include），保证"审批任务里看得见的文档"与"文档台账里看得见"是同一套口径。
 */
@Mapper
public interface WorkflowTaskMapper extends BaseMapper<WorkflowApprovalTask> {

    /** 审批任务分页查询 */
    IPage<WorkflowTaskVo> selectTaskPage(IPage<WorkflowTaskVo> page,
                                         @Param("query") WorkflowTaskQuery query,
                                         @Param("access") DocumentAccessFilter access);

    /** 审批任务详情（看不见的任务按"不存在"处理） */
    WorkflowTaskDetailVo selectTaskDetail(@Param("id") Long id,
                                          @Param("access") DocumentAccessFilter access);
}
