package com.twd.doccenter.module.open.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.twd.doccenter.module.open.dto.OpenDocumentQuery;
import com.twd.doccenter.module.open.vo.OpenDocumentExtValueVo;
import com.twd.doccenter.module.open.vo.OpenDocumentRowVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 开放接口的查询 mapper（需求 M11-002、M11-004）。
 *
 * <p><b>这里没有权限与数据范围过滤</b>，与需求业务规则一致：「当前开放接口未校验调用方身份且不判断文档
 * 访问策略，建议通过网络访问控制限定调用范围」，所以开放接口只做结果过滤（未删除、已发布、
 * 当前版本原文件上传成功），不加鉴权（AGENTS.md 第 7 节：不要擅自加鉴权破坏调用方约定）。
 *
 * <p>删除后的文档：本项目的删除是物理删除（只有草稿能删，已发布及以后走作废/归档），
 * 因此"未删除"就等于"记录还在"，不需要额外的删除标记条件。
 */
@Mapper
public interface OpenApiMapper {

    /** 组合查询已发布文档（分类编码、文档编号、文档名称、自定义字段） */
    IPage<OpenDocumentRowVo> selectOpenDocumentPage(IPage<OpenDocumentRowVo> page,
                                                    @Param("query") OpenDocumentQuery query);

    /** 一批文档的扩展字段值（一次查完，service 按文档分组，避免 N+1） */
    List<OpenDocumentExtValueVo> selectDocumentExtValues(@Param("documentIds") List<Long> documentIds);
}
