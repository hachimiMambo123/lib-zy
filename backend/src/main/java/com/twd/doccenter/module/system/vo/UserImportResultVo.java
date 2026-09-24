package com.twd.doccenter.module.system.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 用户批量导入结果（需求 M03-003）。
 *
 * <p>整批校验通过才写入：只要有一行不合格就整批不导入，并把每一行的原因列出来，
 * 避免留下"半批数据"——一半成功一半失败时，用户既不敢重跑，也难以手工比对缺了谁。
 * 因此结果里的 {@code successCount} 要么是全量，要么是 0。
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

    /** 标记整批未导入，前端据此提示"已全部回滚，请修正后重新导入" */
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
