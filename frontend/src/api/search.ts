import { post, put } from '@/api/request'
import type { SearchResult, BusinessQueryResult } from '@/types/search'

export function queryDocumentSearch(question: string): Promise<SearchResult> {
  return post<SearchResult>('/doc/search/query', { question }, { timeout: 90000 })
}
export function setSearchActivation(enabled: boolean, cloudTransferConfirmed: boolean): Promise<void> {
  return put<void>('/doc/search/activation', { enabled, cloudTransferConfirmed })
}

export function queryBusinessSearch(question: string): Promise<BusinessQueryResult> {
  return post<BusinessQueryResult>('/doc/search/business-query', { question })
}
