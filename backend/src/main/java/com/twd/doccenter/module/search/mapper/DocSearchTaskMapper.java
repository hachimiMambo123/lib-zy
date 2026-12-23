package com.twd.doccenter.module.search.mapper;

import com.twd.doccenter.module.search.entity.DocSearchTask;
import org.apache.ibatis.annotations.*;
import java.util.List;

@Mapper
public interface DocSearchTaskMapper {
    @Select("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name IN ('doc_search_chunk','doc_search_task')")
    int tablesReady();
    void reconcile(@Param("id") Long documentId);
    void enqueue(@Param("id") Long documentId);
    List<DocSearchTask> claimable();
    int claim(@Param("id") Long id, @Param("token") String token);
    int complete(@Param("id") Long id, @Param("revision") Long revision, @Param("token") String token);
    int retry(@Param("id") Long id, @Param("revision") Long revision, @Param("token") String token,
              @Param("category") String category, @Param("permanent") boolean permanent);
}
