package com.twd.doccenter.module.system.service;

import com.twd.doccenter.module.system.vo.AccountCheckRoleVo;
import com.twd.doccenter.module.system.vo.AccountCheckUserVo;
import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;

class AccountCheckRulesTest {
    private final LocalDateTime now = LocalDateTime.of(2026, 12, 20, 9, 0);

    @Test
    void inactiveBoundaryAndNeverLoggedInUseTheCorrectBaseline() {
        var user = healthy();
        user.setLastLoginTime(now.minusDays(90));
        assertThat(reasons(user)).anyMatch(s -> s.contains("连续90天"));
        user.setLastLoginTime(now.minusDays(90).plusSeconds(1));
        assertThat(reasons(user)).isEmpty();
        user.setLastLoginTime(null);
        user.setCreatedAt(now.minusDays(90));
        assertThat(reasons(user)).anyMatch(s -> s.contains("从未登录"));
        user.setCreatedAt(now.minusDays(89));
        assertThat(reasons(user)).isEmpty();
    }

    @Test
    void missingProfileCombinesReasonsButEitherContactIsEnough() {
        var user = healthy();
        user.setEmail(" ");
        user.setMobile("\t");
        user.setRealName(" ");
        user.setDeptId(null);
        user.setExistingDeptId(null);
        assertThat(reasons(user)).singleElement().asString().contains("姓名", "所属部门", "联系方式");
        user.setMobile("12345678900");
        assertThat(reasons(user)).noneMatch(s -> s.contains("联系方式"));
    }

    @Test
    void normalDisabledAccountIsExcludedAndInvalidStatusIsReported() {
        var user = healthy();
        user.setStatus(0);
        user.setLastLoginTime(now.minusYears(1));
        user.setRealName(null);
        assertThat(reasons(user)).isEmpty();
        user.setStatus(8);
        assertThat(reasons(user)).anyMatch(s -> s.contains("状态值"));
        user.setStatus(null);
        assertThat(reasons(user)).anyMatch(s -> s.contains("状态值"));
    }

    @Test
    void enabledAccountsCheckDepartmentAndEffectiveRolesWithAdminException() {
        var user = healthy();
        user.setExistingDeptId(null);
        assertThat(reasons(user)).anyMatch(s -> s.contains("部门不存在"));
        user.setExistingDeptId(10L);
        user.setDeptStatus(0);
        assertThat(reasons(user)).anyMatch(s -> s.contains("部门未启用"));
        user.setDeptStatus(1);
        assertThat(AccountCheckRules.reasons(user, List.of(), now)).anyMatch(s -> s.contains("没有有效"));
        user.setIsAdmin(1);
        assertThat(AccountCheckRules.reasons(user, List.of(), now)).isEmpty();
    }

    @Test
    void broadRolesRequireThreeDistinctRolesOrTwoIncludingAllData() {
        var user = healthy();
        var a = role(1, 1);
        var b = role(2, 2);
        var all = role(3, 4);
        assertThat(AccountCheckRules.reasons(user, List.of(a, a, b), now)).isEmpty();
        assertThat(AccountCheckRules.reasons(user, List.of(all), now)).isEmpty();
        assertThat(AccountCheckRules.reasons(user, List.of(a, all), now)).singleElement().asString()
                .contains("可能过宽", "共2个", "全部数据", "ID=3");
        assertThat(AccountCheckRules.reasons(user, List.of(a, b, role(4, 3)), now))
                .anyMatch(s -> s.contains("共3个"));
        user.setIsAdmin(1);
        assertThat(AccountCheckRules.reasons(user, List.of(a, b, all), now)).isEmpty();
    }

    private List<String> reasons(AccountCheckUserVo user) {
        return AccountCheckRules.reasons(user, List.of(role(1, 1)), now);
    }

    private AccountCheckUserVo healthy() {
        var user = new AccountCheckUserVo();
        user.setId(5L);
        user.setUsername("account");
        user.setRealName("用户");
        user.setEmail("contact@example.test");
        user.setDeptId(10L);
        user.setExistingDeptId(10L);
        user.setDeptStatus(1);
        user.setStatus(1);
        user.setIsAdmin(0);
        user.setLastLoginTime(now);
        return user;
    }

    private AccountCheckRoleVo role(long id, int scope) {
        var role = new AccountCheckRoleVo();
        role.setRoleId(id);
        role.setRoleName("角色" + id);
        role.setDataScope(scope);
        return role;
    }
}
