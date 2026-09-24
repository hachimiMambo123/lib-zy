package com.twd.doccenter.module.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统配置（{@code sys_config}）。
 *
 * <p>存放影响全局运行的业务参数（上传大小限制、允许的后缀、审批开关等），
 * 键 {@code config_key} 全局唯一；{@code value_type} 决定 {@code config_value} 的格式，
 * 写入前按类型校验（见 {@code ConfigService}）。
 */
@Data
@TableName("sys_config")
public class SysConfig {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 配置键，全局唯一 */
    private String configKey;

    /** 配置名称 */
    private String configName;

    /** 配置值 */
    private String configValue;

    /** 值类型：1字符串 2数字 3布尔 4JSON */
    private Integer valueType;

    /** 备注 */
    private String remark;

    /** 配置状态：1启用 0停用 */
    private Integer status;

    /** 创建时间（数据库默认值维护） */
    private LocalDateTime createdAt;

    /** 更新时间（数据库 ON UPDATE 维护） */
    private LocalDateTime updatedAt;
}
