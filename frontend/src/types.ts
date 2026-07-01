export type ReviewStatus = 'PENDING' | 'RUNNING' | 'COMPLETED' | 'FAILED'
export type RiskLevel = 'LOW' | 'MEDIUM' | 'HIGH'
export type Severity = 'P0' | 'P1' | 'P2' | 'P3'
export type Confidence = 'LOW' | 'MEDIUM' | 'HIGH'
export type FindingStatus = 'PENDING' | 'ACCEPTED' | 'IGNORED' | 'PUBLISHED'

export interface ReviewTask {
  id: number
  prUrl: string
  repoOwner?: string
  repoName?: string
  prNumber?: number
  title?: string
  author?: string
  status: ReviewStatus
  summary?: string
  riskLevel?: RiskLevel
  errorMessage?: string
  changedFileCount?: number
  additions?: number
  deletions?: number
  createdAt?: string
  updatedAt?: string
}

export interface ChangedFile {
  id: number
  filePath: string
  status?: string
  additions?: number
  deletions?: number
  changes?: number
  patch?: string
  riskLevel?: RiskLevel
}

export interface ReviewFinding {
  id: number
  fileId?: number
  filePath?: string
  lineNumber?: number
  severity?: Severity
  confidence?: Confidence
  category?: string
  title?: string
  description?: string
  suggestion?: string
  status?: FindingStatus
}

export interface ReviewDetail {
  task: ReviewTask
  files: ChangedFile[]
  findings: ReviewFinding[]
}
