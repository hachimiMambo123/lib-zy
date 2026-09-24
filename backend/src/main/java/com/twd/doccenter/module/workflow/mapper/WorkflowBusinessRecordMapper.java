package com.twd.doccenter.module.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.twd.doccenter.module.workflow.entity.WorkflowBusinessRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 业务审核主记录 mapper（{@code wf_business_record}）。
 *
 * <p>查询条件都用 MyBatis-Plus 的 wrapper 组合，不另写 XML。
 * 唯一的写入约束在数据库上：生成列 {@code active_business_id} + 唯一索引
 * {@code uk_wf_business_record_active}，发起审批时捕获 {@code DuplicateKeyException} 兜底。
 */
@Mapper
public interface WorkflowBusinessRecordMapper extends BaseMapper<WorkflowBusinessRecord> {
}
