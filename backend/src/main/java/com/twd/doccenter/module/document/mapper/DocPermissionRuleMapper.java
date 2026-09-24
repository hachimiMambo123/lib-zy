package com.twd.doccenter.module.document.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.twd.doccenter.module.document.entity.DocPermissionRule;
import com.twd.doccenter.module.document.vo.PermissionRuleVo;
import com.twd.doccenter.module.document.vo.PermissionSubjectVo;
import com.twd.doccenter.module.document.vo.PermissionTargetVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 文档权限规则 mapper。
 *
 * <p>规则的目标可以是分类或文档、主体可以是角色、部门或用户（都是别的模块的表），
 * 列表要把目标名称与主体名称一起带出来，因此在这里做只读关联查询
 * （与系统管理的用户列表 join 部门是同一做法）。被删除的目标或主体关联为空，
 * 名称显示为 null，由前端展示成"—"。
 */
@Mapper
public interface DocPermissionRuleMapper extends BaseMapper<DocPermissionRule> {

    /** 某个对象（分类 / 文档）上的权限规则，带目标与主体名称 */
    List<PermissionRuleVo> selectRules(@Param("targetType") Integer targetType,
                                      @Param("targetId") Long targetId);

    /** 权限规则分页查询（集中维护页用，可按目标类型与目标过滤） */
    IPage<PermissionRuleVo> selectRulePage(IPage<PermissionRuleVo> page,
                                          @Param("targetType") Integer targetType,
                                          @Param("targetId") Long targetId);

    /** 主体候选项：启用角色 */
    List<PermissionSubjectVo> selectRoleSubjects();

    /** 主体候选项：启用部门 */
    List<PermissionSubjectVo> selectDeptSubjects();

    /** 主体候选项：启用用户，可按账号或姓名模糊搜索 */
    List<PermissionSubjectVo> selectUserSubjects(@Param("keyword") String keyword);

    /** 目标候选项：启用分类 */
    List<PermissionTargetVo> selectCategoryTargets(@Param("keyword") String keyword);

    /** 目标候选项：未删除的文档（文档表归模块五，这里只读） */
    List<PermissionTargetVo> selectDocumentTargets(@Param("keyword") String keyword);
}
