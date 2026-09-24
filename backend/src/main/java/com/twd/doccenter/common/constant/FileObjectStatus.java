package com.twd.doccenter.common.constant;

/**
 * 文件对象上传状态字典：{@code doc_file_object.upload_status}（AGENTS.md 第 6 节）。
 *
 * <p>注意与 {@link FileUploadStatus}（{@code doc_version.file_upload_status}，四态）区分：
 * 本字典是"这个对象在存储里是否存在"的两态结果。
 */
public final class FileObjectStatus {

    /** 上传成功 */
    public static final int SUCCESS = 1;

    /** 上传失败 */
    public static final int FAILED = 0;

    private FileObjectStatus() {
    }
}
