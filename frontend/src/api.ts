import axios from 'axios'
import type { ReviewDetail, ReviewTask } from './types'

const request = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 30000
})

export async function createReviewTask(payload: { prUrl: string; githubToken?: string }) {
  const { data } = await request.post<ReviewTask>('/review-tasks', payload)
  return data
}

export async function getReviewTask(id: string | number) {
  const { data } = await request.get<ReviewDetail>(`/review-tasks/${id}`)
  return data
}

export async function listReviewTasks() {
  const { data } = await request.get<ReviewTask[]>('/review-tasks')
  return data
}
