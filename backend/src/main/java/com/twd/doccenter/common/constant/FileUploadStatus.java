package com.twd.doccenter.common.constant;

/**
 * 版本文件上传状态字典：{@code doc_version.file_upload_status}（AGENTS.md 第 6 节）。
 *
 * <p>这是"某个版本的文件传到了哪一步"的四态；文件对象本身的状态只有成功/失败两态，
 * 见 {@link FileObjectStatus}。模块九只产出 {@link #SUCCESS} 的文件对象，
 * 版本上的状态流转（待上传 → 上传中 → 上传成功/失败）由模块五在上传版本时维护。
 */
public final class FileUploadStatus {

    /** 待上传 */
    public static final int PENDING = 0;

    /** 上传中 */
    public static final int UPLOADING = 1;

    /** 上传成功 */
    public static final int SUCCESS = 2;

    /** 上传失败 */
    public static final int FAILED = 3;

    private FileUploadStatus() {
    }
}
