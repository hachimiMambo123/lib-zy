package com.twd.doccenter.module.system.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 用户批量导入结果（需求 M03-003）。
 *
 * <p>合格行写入，问题行跳过，并返回逐行错误明细。
 */
@Data
public class UserImportResultVo {

    /** 表格中的数据行数（不含表头与空行） */
    private int totalRows;

    /** 成功导入条数 */
    private int successCount;

    /** 失败条数，等于错误明细条数 */
    private int failureCount;

    /** 失败明细，逐行说明原因 */
    private List<RowError> errors = new ArrayList<>();

    /** 兼容旧调用方的失败标记方法 */
    public void markAllFailed() {
        this.successCount = 0;
        this.failureCount = errors.size();
    }

    /** 单行错误 */
    @Data
    public static class RowError {

        /** 表格行号（含表头，即 Excel 里看到的行号，便于直接定位） */
        private final int rowNum;

        /** 失败原因 */
        private final String message;

        public RowError(int rowNum, String message) {
            this.rowNum = rowNum;
            this.message = message;
        }
    }
}
