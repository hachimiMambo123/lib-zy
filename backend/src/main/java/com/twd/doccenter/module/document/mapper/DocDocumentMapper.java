package com.twd.doccenter.module.document.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.twd.doccenter.module.document.dto.DocumentAccessFilter;
import com.twd.doccenter.module.document.dto.DocumentQuery;
import com.twd.doccenter.module.document.entity.DocDocument;
import com.twd.doccenter.module.document.vo.DocumentDetailVo;
import com.twd.doccenter.module.document.vo.DocumentExtValueVo;
import com.twd.doccenter.module.document.vo.DocumentVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 文档主记录 mapper：台账查询、详情、扩展字段汇总，以及被分类/版本规则删除前的只读计数。
 *
 * <p>「谁能看见哪些文档」的两层过滤（部门数据范围 + 文档访问策略）写在 XML 的可见性片段里，
 * 台账列表与详情共用同一段 SQL——两处口径必须一致，否则会出现"列表里有、点进去 403"。
 */
@Mapper
public interface DocDocumentMapper extends BaseMapper<DocDocument> {

    /** 台账分页查询（筛选条件 + 可见性过滤） */
    IPage<DocumentVo> selectDocumentPage(IPage<DocumentVo> page,
                                         @Param("query") DocumentQuery query,
                                         @Param("access") DocumentAccessFilter access);

    /** 文档详情（同样带可见性过滤：看不见的文档按"不存在"处理，不泄露它的存在） */
    DocumentDetailVo selectDocumentDetail(@Param("id") Long id,
                                         @Param("access") DocumentAccessFilter access);

    /** 直接子级数量 */
    int countChildren(@Param("documentId") Long documentId);

    /** 一批文档的扩展字段值汇总（列表页的「扩展字段」列，一次查完避免 N+1） */
    List<DocumentExtValueVo> selectExtSummaries(@Param("documentIds") List<Long> documentIds);

    /** 文档是否存在（未删除），存在返回 1 */
    int countExisting(@Param("documentId") Long documentId);

    /** 有多少文档绑定了这条版本规则 */
    long countByVersionRule(@Param("ruleId") Long ruleId);
}
