package com.twd.doccenter.module.document.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新增 / 编辑标签（需求 M05-015：标签名称、颜色与备注）。
 *
 * <p>颜色接受十六进制（如 {@code #f56c6c}）或 Element Plus 的主题色名，
 * 因此只做长度与基本格式约束，不强制某一种写法。
 */
@Data
public class TagSaveRequest {

    /** 标签名称，全局唯一 */
    @NotBlank(message = "请输入标签名称")
    @Size(max = 64, message = "标签名称不能超过 64 个字符")
    private String tagName;

    /** 标签颜色值，如 #f56c6c */
    @Size(max = 32, message = "颜色值不能超过 32 个字符")
    @Pattern(regexp = "^$|^#([0-9a-fA-F]{3}|[0-9a-fA-F]{6})$|^[a-zA-Z]+$",
            message = "颜色值需为十六进制（如 #f56c6c）或颜色名")
    private String color;
}
