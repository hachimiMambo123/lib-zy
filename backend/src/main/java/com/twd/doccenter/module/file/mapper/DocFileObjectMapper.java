package com.twd.doccenter.module.file.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.twd.doccenter.module.file.entity.DocFileObject;
import com.twd.doccenter.module.file.vo.DocFileVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 文件对象 mapper。
 *
 * <p>"按文档 / 按版本查文件"与"按文件反查所属文档版本"要连 {@code doc_version}、{@code doc_document}
 * 两张表，写在 XML 里（AGENTS.md 第 8 节：复杂查询写 XML）。这两张表的写入归模块五，
 * 本模块只做只读关联，用于满足需求 M09-002 的"根据文档或版本查询文件详情"。
 */
@Mapper
public interface DocFileObjectMapper extends BaseMapper<DocFileObject> {

    /**
     * 按文档或按版本查文件：该范围内全部版本的原始文件与预览件，按版本序号倒序。
     * 两个条件都给时按交集处理；调用方保证至少给一个。
     */
    List<DocFileVo> selectVersionFiles(@Param("documentId") Long documentId,
                                       @Param("versionId") Long versionId);

    /**
     * 按文件反查它挂在哪个文档版本上（可能为空：通用上传后还没关联到版本），
     * 用于写文档访问日志与判断下载的是原件还是受控件。
     */
    DocFileVo selectFileOwner(@Param("fileId") Long fileId);

    /**
     * 按版本查它所属的文档编号：只给版本条件查文件时，先拿文档编号做文档级权限判定。
     * 版本不存在时返回 {@code null}，调用方按"查不到就没有可返回的行"处理。
     */
    Long selectDocumentIdByVersionId(@Param("versionId") Long versionId);
}
