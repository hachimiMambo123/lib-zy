package com.twd.doccenter.module.document.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.twd.doccenter.module.document.entity.DocCategoryField;
import com.twd.doccenter.module.document.vo.CategoryFieldVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 分类扩展字段 mapper。
 *
 * <p>「生效字段」= 本级字段（含停用，否则停用后再也没有地方启用回来）+ 祖先分类的<b>启用</b>字段，
 * 用 MySQL 8 的递归 CTE 一次查出，见 XML。
 */
@Mapper
public interface DocCategoryFieldMapper extends BaseMapper<DocCategoryField> {

    /** 某分类的生效字段列表：本级在前，然后由近及远；同一来源内按排序号 */
    List<CategoryFieldVo> selectEffectiveFields(@Param("categoryId") Long categoryId);

    /**
     * 该字段已录入过值的文档数量（删除字段前的前置校验）。
     *
     * <p>字段值表 {@code doc_document_ext} 的写入归模块五，这里只做只读计数：
     * 已经录过值的字段不该被删掉，否则文档数据会变成孤儿，应该改成停用。
     */
    long countFieldValues(@Param("fieldId") Long fieldId);
}
