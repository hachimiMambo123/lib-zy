package com.twd.doccenter.common.constant;

/**
 * 系统配置值类型字典：{@code sys_config.value_type}（AGENTS.md 第 6 节）。
 *
 * <p>页面上按类型显示为「文本 / 数字 / 布尔 / JSON」，保存时按同一份取值校验配置值格式，
 * 避免把非法内容写进去后由使用方（上传限制、审批开关等）在运行期才发现。
 */
public final class ConfigValueType {

    /** 字符串 */
    public static final int TEXT = 1;

    /** 数字 */
    public static final int NUMBER = 2;

    /** 布尔 */
    public static final int BOOLEAN = 3;

    /** JSON */
    public static final int JSON = 4;

    private ConfigValueType() {
    }

    public static boolean isValid(Integer valueType) {
        return valueType != null && valueType >= TEXT && valueType <= JSON;
    }
}
