package com.twd.doccenter.module.system.service;

import com.twd.doccenter.module.system.vo.AccountCheckRoleVo;
import com.twd.doccenter.module.system.vo.AccountCheckUserVo;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/** 只提示人工核查，不改变账号状态，也不把正常停用或超管身份当作异常。 */
public final class AccountCheckRules {
    private AccountCheckRules() { }

    public static List<String> reasons(AccountCheckUserVo user, List<AccountCheckRoleVo> roles, LocalDateTime now) {
        if (Objects.equals(user.getStatus(), 0)) return List.of();
        List<String> reasons = new ArrayList<>();
        LocalDateTime baseline = user.getLastLoginTime() == null ? user.getCreatedAt() : user.getLastLoginTime();
        if (baseline != null && !baseline.isAfter(now.minusDays(90))) {
            reasons.add(user.getLastLoginTime() == null
                    ? "长期未登录：创建已满90天且从未登录" : "长期未登录：连续90天未登录");
        }

        List<String> missing = new ArrayList<>();
        if (blank(user.getRealName())) missing.add("姓名");
        if (user.getDeptId() == null) missing.add("所属部门");
        if (blank(user.getMobile()) && blank(user.getEmail())) missing.add("联系方式（手机号和邮箱均未填）");
        if (!missing.isEmpty()) reasons.add("资料不完整：缺少" + String.join("、", missing));

        // SQL 只返回启用角色；按角色 ID 去重，组合数量不受重复绑定影响。
        var distinct = new LinkedHashMap<Long, AccountCheckRoleVo>();
        for (var role : roles) distinct.putIfAbsent(role.getRoleId(), role);
        boolean admin = Objects.equals(user.getIsAdmin(), 1);
        if (!Objects.equals(user.getStatus(), 1)) {
            reasons.add("账号状态异常：状态值不属于启用/停用");
        } else {
            if (user.getDeptId() != null && user.getExistingDeptId() == null) {
                reasons.add("账号状态异常：所属部门不存在");
            } else if (user.getExistingDeptId() != null && !Objects.equals(user.getDeptStatus(), 1)) {
                reasons.add("账号状态异常：所属部门未启用");
            }
            if (!admin && distinct.isEmpty()) reasons.add("账号状态异常：没有有效的启用角色");
        }
        if (!admin && (distinct.size() >= 3 || (distinct.size() >= 2
                && distinct.values().stream().anyMatch(role -> Objects.equals(role.getDataScope(), 4))))) {
            String names = distinct.values().stream()
                    .map(role -> oneLine(role.getRoleName()) + "（ID=" + role.getRoleId()
                            + (Objects.equals(role.getDataScope(), 4) ? "，全部数据" : "") + "）")
                    .collect(Collectors.joining("、"));
            // 角色名称极多时仍给出总数和可核查的角色 ID，避免单个账号超过 TEXT 容量。
            if (names.length() > 1000) names = names.substring(0, 1000) + "…（完整配置请到用户管理查看）";
            reasons.add("角色组合可能过宽：共" + distinct.size() + "个启用角色：" + names + "，请人工核查");
        }
        return List.copyOf(reasons);
    }

    public static String oneLine(String value) {
        return value == null ? "" : value.replace('\n', ' ').replace('\r', ' ').strip();
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
