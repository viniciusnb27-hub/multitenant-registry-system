export interface ApiProblemDetail {
  type: string
  title: string
  status: number
  detail: string
  instance: string
  code: string
  timestamp: string
  correlationId: string
  fieldErrors?: Record<string, string>
}
