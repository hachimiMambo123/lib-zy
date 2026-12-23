export interface SearchSource {
  citationId: string
  documentId: number
  documentNo: string
  documentName: string
  versionId: number
  versionNo: string
  chunkId: number
  locator: string
  snippet: string
  score: number
}
export interface SearchResult {
  answer: string
  answerAvailable: boolean
  retrievalMode: 'KEYWORD' | 'HYBRID'
  message: string
  sources: SearchSource[]
}
export interface BusinessQueryRow {
  type: 'DOCUMENT' | 'APPROVAL'
  documentId?: number
  documentNo?: string
  documentName?: string
  versionNo?: string
  status: string
  time?: string
  detail?: string
}
export interface BusinessQueryResult {
  intent: string
  summary: string
  supported: boolean
  rows: BusinessQueryRow[]
}
