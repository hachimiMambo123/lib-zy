package com.twd.doccenter.module.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.twd.doccenter.module.system.entity.SysDept;
import com.twd.doccenter.module.system.vo.DeptUserCountVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 系统部门 mapper。
 *
 * <p>部门树在 service 里用一次查询 + 内存组装完成（部门数量有限，不必递归查库）。
 * 自定义 SQL 只有删除前的引用检查一条：要同时看下级部门、用户归属、角色部门范围与文档归属。
 */
@Mapper
public interface SysDeptMapper extends BaseMapper<SysDept> {

    /**
     * 查询该部门仍被哪些数据引用（用于删除前的确认）。
     *
     * <p>返回可读的引用说明与条数，例如「下级部门（共 2 个）」；没有引用时返回空集合。
     */
    List<String> selectDeptReferences(@Param("deptId") Long deptId);

    /** 按部门统计直接归属用户数 */
    List<DeptUserCountVo> selectUserCountsByDept();
}
