package com.twd.doccenter.module.document.dto;

import com.twd.doccenter.common.constant.EnableStatus;
import com.twd.doccenter.common.constant.YesNo;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 新增 / 编辑分类扩展字段（需求 M04-007）。
 *
 * <p>字段与线上「新增扩展字段」弹窗一一对应：字段名称、字段编码、字段类型、必填、可搜索、
 * 排序、状态；字段类型为下拉时额外给选项列表。
 *
 * <p><b>字段编码在编辑时不参与</b>：表结构规定它全局唯一且创建后不可修改
 * （{@code doc_document_ext} 里的字段值就是按它索引的），编辑接口忽略这个字段。
 */
@Data
public class CategoryFieldSaveRequest {

    /** 字段名称 */
    @NotBlank(message = "请输入字段名称")
    @Size(max = 128, message = "字段名称不能超过 128 个字符")
    private String fieldName;

    /** 字段编码，新增时必填、全局唯一；编辑时忽略 */
    @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_]{0,63}$",
            message = "字段编码需以字母开头，只能包含字母、数字与下划线，最长 64 个字符")
    private String fieldCode;

    /** 字段类型：1文本 2数字 3日期 4下拉 5布尔 */
    @NotNull(message = "请选择字段类型")
    @Min(value = 1, message = "字段类型不正确")
    @Max(value = 5, message = "字段类型不正确")
    private Integer fieldType;

    /** 是否必填：1是 0否，不传按否处理 */
    private Integer isRequired;

    /** 是否支持搜索：1是 0否，不传按是处理 */
    private Integer isSearchable;

    /** 排序号，越小越靠前 */
    private Integer sortNo;

    /** 下拉选项（字段类型为下拉时必填，至少一项） */
    private List<@NotBlank(message = "下拉选项不能为空") @Size(max = 128, message = "下拉选项不能超过 128 个字符") String> options;

    /** 状态：1启用 0停用，不传按启用处理 */
    private Integer status;

    /** 是否必填兜底：不传视为否 */
    public Integer requiredOrDefault() {
        return isRequired == null ? YesNo.NO : isRequired;
    }

    /** 是否可搜索兜底：不传视为是（与表结构默认值一致） */
    public Integer searchableOrDefault() {
        return isSearchable == null ? YesNo.YES : isSearchable;
    }

    /** 状态兜底：不传视为启用 */
    public Integer statusOrDefault() {
        return status == null ? EnableStatus.ENABLED : status;
    }
}
