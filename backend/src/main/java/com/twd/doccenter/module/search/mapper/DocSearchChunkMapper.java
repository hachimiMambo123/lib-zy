package com.twd.doccenter.module.search.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.twd.doccenter.module.search.entity.DocSearchChunk;
import org.apache.ibatis.annotations.*;
import java.util.List;

@Mapper
public interface DocSearchChunkMapper extends BaseMapper<DocSearchChunk> {
    List<DocSearchChunk> keyword(@Param("question") String question, @Param("ids") List<Long> ids);
}
