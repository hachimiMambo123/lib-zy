package com.twd.doccenter.module.document.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.twd.doccenter.module.document.entity.DocVersion;
import com.twd.doccenter.module.document.vo.DocumentVersionVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 文档版本 mapper（写入方是模块五，文件服务只读关联它）。
 */
@Mapper
public interface DocVersionMapper extends BaseMapper<DocVersion> {

    /** 某文档的全部版本（含文件信息），当前版本排最前，其余按版本序号倒序 */
    List<DocumentVersionVo> selectVersions(@Param("documentId") Long documentId);

    /** 单个版本（含文件信息） */
    DocumentVersionVo selectVersion(@Param("documentId") Long documentId, @Param("versionId") Long versionId);

    /** 该文档已有的版本号（版本号生成时用来算下一个号） */
    List<String> selectVersionNos(@Param("documentId") Long documentId);

    /** 当前最大的版本序号（并发撞车时靠唯一索引兜底后重试，这里只是第一次尝试的起点） */
    Integer selectMaxSeq(@Param("documentId") Long documentId);
}
