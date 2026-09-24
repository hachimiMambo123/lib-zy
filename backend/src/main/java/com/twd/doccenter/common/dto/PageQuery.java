package com.twd.doccenter.common.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 分页查询入参基类，各模块的列表查询 DTO 继承本类。
 *
 * <p>继承时注意加 {@code @EqualsAndHashCode(callSuper = true)}，否则 Lombok 生成的不再方法会漏掉分页字段。
 */
@Data
public class PageQuery {

    /** 每页条数硬上限，与开放接口的分页上限口径保持一致，服务端强制生效 */
    public static final long MAX_PAGE_SIZE = 200L;

    @Min(value = 1, message = "页码不能小于 1")
    private long pageNum = 1L;

    @Min(value = 1, message = "每页条数不能小于 1")
    @Max(value = MAX_PAGE_SIZE, message = "每页条数不能超过 200")
    private long pageSize = 10L;
}
