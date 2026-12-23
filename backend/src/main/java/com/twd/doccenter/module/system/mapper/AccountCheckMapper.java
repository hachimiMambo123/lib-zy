package com.twd.doccenter.module.system.mapper;

import com.twd.doccenter.module.system.vo.AccountCheckRoleVo;
import com.twd.doccenter.module.system.vo.AccountCheckUserVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface AccountCheckMapper {
    List<AccountCheckUserVo> selectAccountsAfter(@Param("afterId") long afterId, @Param("limit") int limit);
    List<AccountCheckRoleVo> selectEnabledRoles(@Param("userIds") List<Long> userIds);
    List<Long> selectEnabledAdminIds();
}
