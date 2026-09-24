package com.twd.doccenter.module.system.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新增／编辑系统配置入参（需求 M03-020 / M03-021）。
 *
 * <p>字段口径与线上「新增配置」表单一致：配置键、配置名称、值类型、状态、配置值、备注。
 * 值的格式按「值类型」在 service 里校验（数字 / 布尔 / JSON），不符合就不入库——
 * 免得使用方（上传限制、审批开关等）在运行期才发现配置读不出来。
 */
@Data
public class ConfigSaveRequest {

    @NotBlank(message = "请输入配置键")
    @Size(max = 128, message = "配置键长度不能超过 128 个字符")
    @Pattern(regexp = "^[A-Za-z0-9_.-]+$", message = "配置键只能包含字母、数字、点、下划线和中划线")
    private String configKey;

    @NotBlank(message = "请输入配置名称")
    @Size(max = 128, message = "配置名称长度不能超过 128 个字符")
    private String configName;

    /** 值类型：1字符串 2数字 3布尔 4JSON */
    @NotNull(message = "请选择值类型")
    @Min(value = 1, message = "值类型取值不正确")
    @Max(value = 4, message = "值类型取值不正确")
    private Integer valueType;

    @NotBlank(message = "请输入配置值")
    private String configValue;

    /** 状态：1启用 0停用，为空时按启用处理 */
    private Integer status;

    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    private String remark;
}
