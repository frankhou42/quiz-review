export interface QuizLine {
  id: number
  title: string
  questions: number
}
export interface Choice {
  place: number
  text: string
}
export interface Question {
  id: number
  text: string
  choices: Choice[]
}
export interface Attempt {
  id: number
  title: string
  retryOf: number | null
  submitted: boolean
  questions: Question[]
}
export interface Missed {
  questionId: number
  text: string
  choices: Choice[]
  yours: number | null
  right: number
  explanation: string
}
export interface Review {
  attemptId: number
  title: string
  retryOf: number | null
  score: number
  questions: number
  missed: Missed[]
}

export class Failed extends Error {
  constructor(
    message: string,
    readonly status: number,
  ) {
    super(message)
  }
}

async function send(path: string, init?: RequestInit): Promise<Response> {
  let r: Response
  try {
    r = await fetch('/api' + path, { signal: AbortSignal.timeout(15_000), ...init })
  } catch {
    throw new Failed('The server can’t be reached. Please try again.', 0)
  }
  if (r.ok) return r
  const body = (await r.json().catch(() => null)) as { message?: string } | null
  throw new Failed(body?.message ?? `The server answered with an error (${r.status}).`, r.status)
}

export async function read<T>(path: string): Promise<T> {
  return (await (await send(path)).json()) as T
}

/** Every change needs a fresh token, because signing in and out makes the old one invalid. */
async function change(path: string, type: string, body?: BodyInit): Promise<Response> {
  const t = await read<{ header: string; token: string }>('/csrf')
  return send(path, { method: 'POST', headers: { 'Content-Type': type, [t.header]: t.token }, body })
}

export async function post<T>(path: string, body?: unknown): Promise<T> {
  const r = await change(path, 'application/json', body === undefined ? undefined : JSON.stringify(body))
  return (await r.json()) as T
}

export async function signIn(username: string, password: string): Promise<void> {
  const form = new URLSearchParams({ username, password })
  await change('/login', 'application/x-www-form-urlencoded', form.toString())
}

export async function signOut(): Promise<void> {
  await change('/logout', 'application/x-www-form-urlencoded')
}
