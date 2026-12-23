package com.twd.doccenter.module.notification.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.twd.doccenter.module.notification.entity.SysNotification;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.twd.doccenter.module.document.dto.DocumentAccessFilter;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface NotificationMapper extends BaseMapper<SysNotification> {
    int insertOnce(SysNotification row);

    List<Long> selectAccountCheckRecipientIds(@Param("eventKey") String eventKey,
            @Param("recipientIds") List<Long> recipientIds);

    IPage<SysNotification> selectVisiblePage(IPage<SysNotification> page,
            @Param("access") DocumentAccessFilter access, @Param("canReview") boolean canReview,
            @Param("unreadOnly") boolean unreadOnly);

    long countVisibleUnread(@Param("access") DocumentAccessFilter access,
            @Param("canReview") boolean canReview);

    SysNotification selectVisible(@Param("id") Long id, @Param("access") DocumentAccessFilter access,
            @Param("canReview") boolean canReview);

    int markVisibleRead(@Param("id") Long id, @Param("access") DocumentAccessFilter access,
            @Param("canReview") boolean canReview);
}
