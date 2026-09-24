package com.twd.doccenter.module.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.twd.doccenter.module.system.dto.UserQuery;
import com.twd.doccenter.module.system.entity.SysUser;
import com.twd.doccenter.module.system.vo.UserVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 系统用户 mapper。
 *
 * <p>登录、个人中心用到的查询用条件构造器表达即可；这里的两条自定义 SQL 各有明确理由：
 * <ul>
 *   <li>{@link #selectUserPage}：用户管理列表要显示所属部门名称，需要 join {@code sys_dept}；</li>
 *   <li>{@link #selectUserReferences}：删除用户前检查是否仍被业务数据引用，
 *       涉及文档与审批表的判断，用一条 SQL 问清楚比逐个模块查更直接。</li>
 * </ul>
 * 两条都写在 XML 里（{@code resources/mapper/system/SysUserMapper.xml}）。
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {

    /**
     * 用户管理列表分页查询，带所属部门名称。
     *
     * <p>四个条件都为空时返回全部；账号与姓名模糊匹配，部门与状态精确匹配。
     */
    IPage<UserVo> selectUserPage(IPage<UserVo> page, @Param("query") UserQuery query);

    /**
     * 查询该用户仍被哪些业务数据引用（用于删除前的确认）。
     *
     * <p>返回可读的引用说明，例如「部门负责人：技术部」；没有引用时返回空集合。
     * 只统计业务表（部门负责人、文档负责人、审批发起人与审核人），
     * 日志表的引用不算——审计记录本身就要保留。
     */
    List<String> selectUserReferences(@Param("userId") Long userId);
}
