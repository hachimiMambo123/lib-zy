import type { ContentRecognition, DocFile, FileObject, FileQuery, FileUrl, UploadPolicy } from '@/types/file'
import { get, post, upload } from '@/api/request'

/**
 * 文件服务接口（模块九）。
 *
 * 权限口径：上传走 `doc:document:uploadInitial` / `doc:document:uploadVersion` /
 * `doc:document:replaceFile` 任一；查看文件 `doc:document:view`；
 * 预览 `doc:document:preview`；下载 `doc:document:download`。
 * 前端按钮按同一套标识显隐，服务端会再校验一次。
 */

/** 上传约束：允许的后缀与单文件大小上限（上传组件用来设置 accept 与提示） */
export function getUploadPolicy(): Promise<UploadPolicy> {
  return get<UploadPolicy>('/files/upload-policy')
}

/** 通用文件上传，返回文件对象信息 */
export function uploadFile(file: File, onProgress?: (percent: number) => void): Promise<FileObject> {
  const formData = new FormData()
  formData.append('file', file)
  return upload<FileObject>('/files/upload', formData, onProgress)
}

/** Recognize metadata suggestions from an uploaded file. */
export function recognizeFileContent(id: number): Promise<ContentRecognition> {
  return post<ContentRecognition>(`/files/${id}/recognition`)
}

/** 文件详情：按文件编号查 */
export function getFile(id: number): Promise<FileObject> {
  return get<FileObject>(`/files/${id}`)
}

/** 按文档或版本查文件（两个条件至少给一个，都给时按交集） */
export function queryFiles(query: FileQuery): Promise<DocFile[]> {
  return get<DocFile[]>('/files', { ...query })
}

/** 在线预览链接（不可预览的格式服务端会返回明确提示） */
export function getPreviewUrl(id: number): Promise<FileUrl> {
  return get<FileUrl>(`/files/${id}/preview-url`)
}

/** 下载链接（附件形式，带原始文件名） */
export function getDownloadUrl(id: number): Promise<FileUrl> {
  return get<FileUrl>(`/files/${id}/download-url`)
}
