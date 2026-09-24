package com.twd.doccenter.common.constant;

/**
 * 文档访问类型字典：{@code doc_access_log.access_type}（AGENTS.md 第 6 节）。
 *
 * <p>写入方是真正执行访问动作的模块：文件服务的在线预览与下载（模块九）记
 * {@link #PREVIEW} / {@link #DOWNLOAD_ORIGINAL} / {@link #DOWNLOAD_CONTROLLED}，
 * 文档详情的查看与历史版本浏览（模块五）记 {@link #VIEW_DETAIL} / {@link #VIEW_HISTORY}。
 */
public final class DocAccessType {

    /** 查看详情 */
    public static final int VIEW_DETAIL = 1;

    /** 在线预览 */
    public static final int PREVIEW = 2;

    /** 下载原件 */
    public static final int DOWNLOAD_ORIGINAL = 3;

    /** 下载受控件 */
    public static final int DOWNLOAD_CONTROLLED = 4;

    /** 查看历史版本 */
    public static final int VIEW_HISTORY = 5;

    private DocAccessType() {
    }
}
