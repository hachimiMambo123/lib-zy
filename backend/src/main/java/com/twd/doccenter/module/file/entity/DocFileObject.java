package com.twd.doccenter.module.file.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文件对象（{@code doc_file_object}）：对象存储里的一个真实文件。
 *
 * <p>文件内容挂在对象存储上，本表只存元数据。两条硬约束（AGENTS.md 第 6 节）：
 * <ul>
 *   <li>{@code object_key} 全局唯一，且必须含 UUID——禁止用可重复的业务名拼路径；</li>
 *   <li>表里的一行代表"存储里确实存在的对象"，所以上传失败不留行（失败只在
 *       {@code sys_oper_log} 与日志里留痕），避免出现指向空对象的记录。</li>
 * </ul>
 */
@Data
@TableName("doc_file_object")
public class DocFileObject {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** MinIO桶名称 */
    private String bucketName;

    /** 对象存储路径Key */
    private String objectKey;

    /** 用户上传时的原始文件名 */
    private String originalFileName;

    /** 系统存储文件名，UUID+小写扩展名 */
    private String storedFileName;

    /** 文件后缀名，小写，不带点 */
    private String fileExt;

    /** 文件MIME类型 */
    private String contentType;

    /** 文件大小，单位字节 */
    private Long fileSize;

    /** 文件MD5摘要 */
    private String fileMd5;

    /** 文件SHA256摘要 */
    private String fileSha256;

    /** 上传状态：1成功 0失败 */
    private Integer uploadStatus;

    /** 存储类型：1MinIO */
    private Integer storageType;

    /** 上传人ID */
    private Long createdBy;

    /** 创建时间（数据库默认值维护） */
    private LocalDateTime createdAt;

    /** 更新时间（数据库 ON UPDATE 维护） */
    private LocalDateTime updatedAt;
}
