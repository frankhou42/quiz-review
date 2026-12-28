import { useCallback, useEffect, useRef, useState, type ReactNode } from 'react'
import { Failed, post, read, signIn, signOut, type Attempt, type QuizLine, type Review } from './api'
import { ReviewView } from './ReviewView'
import { Take } from './Take'

type View =
  | { name: 'start' }
  | { name: 'signIn' }
  | { name: 'list'; quizzes: QuizLine[] }
  | { name: 'take'; attempt: Attempt }
  | { name: 'review'; review: Review }

export function App() {
  const [view, setView] = useState<View>({ name: 'start' })
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  /** Runs one step. An error leaves the current view, and what was typed there, as it is. */
  const step = useCallback(async (work: () => Promise<View>) => {
    setBusy(true)
    setError('')
    try {
      setView(await work())
    } catch (e) {
      if (e instanceof Failed && e.status === 401 && e.message === 'Please sign in.') {
        setView({ name: 'signIn' })
      } else {
        setError((e as Error).message)
      }
    } finally {
      setBusy(false)
    }
  }, [])

  const list = async (): Promise<View> => ({ name: 'list', quizzes: await read<QuizLine[]>('/quizzes') })
  useEffect(() => void step(list), [step])

  const message = error && <p role="alert">{error}</p>
  return (
    <main>
      {view.name === 'start' && (message || <p>Loading…</p>)}
      {view.name === 'signIn' && (
        <SignIn
          busy={busy}
          message={message}
          onSend={(name, password) =>
            void step(async () => {
              await signIn(name, password)
              return list()
            })
          }
        />
      )}
      {view.name === 'list' && (
        <>
          <Heading>Quizzes</Heading>
          {message}
          <ul className="plain">
            {view.quizzes.map((q) => (
              <li key={q.id}>
                <button
                  disabled={busy}
                  onClick={() =>
                    void step(async () => ({
                      name: 'take',
                      attempt: await post<Attempt>(`/quizzes/${q.id}/attempts`),
                    }))
                  }
                >
                  <strong>{q.title}</strong> <span>{q.questions} questions</span>
                </button>
              </li>
            ))}
          </ul>
          <button
            disabled={busy}
            onClick={() =>
              void step(async () => {
                await signOut()
                return { name: 'signIn' }
              })
            }
          >
            Sign out
          </button>
        </>
      )}
      {view.name === 'take' && (
        <Take
          key={view.attempt.id}
          attempt={view.attempt}
          busy={busy}
          message={message}
          onSubmit={(answers) =>
            void step(async () => {
              await post(`/attempts/${view.attempt.id}/submit`, { answers })
              return { name: 'review', review: await read<Review>(`/attempts/${view.attempt.id}/review`) }
            })
          }
        />
      )}
      {view.name === 'review' && (
        <ReviewView
          key={view.review.attemptId}
          review={view.review}
          busy={busy}
          message={message}
          onRetry={() =>
            void step(async () => ({
              name: 'take',
              attempt: await post<Attempt>(`/attempts/${view.review.attemptId}/retry`),
            }))
          }
          onList={() => void step(list)}
        />
      )}
    </main>
  )
}

/** Takes the focus when a view opens, so that a screen reader starts there (F3). */
export function Heading({ children }: { children: ReactNode }) {
  const ref = useRef<HTMLHeadingElement>(null)
  useEffect(() => {
    ref.current?.focus()
    window.scrollTo(0, 0)
  }, [])
  return (
    <h1 ref={ref} tabIndex={-1}>
      {children}
    </h1>
  )
}

function SignIn(p: {
  busy: boolean
  message: ReactNode
  onSend: (name: string, password: string) => void
}) {
  const [name, setName] = useState('')
  const [password, setPassword] = useState('')
  return (
    <>
      <Heading>Sign in</Heading>
      {p.message}
      <form
        onSubmit={(e) => {
          e.preventDefault()
          p.onSend(name, password)
        }}
      >
        <label>
          Name
          <input
            value={name}
            required
            autoComplete="username"
            autoCapitalize="none"
            onChange={(e) => setName(e.target.value)}
          />
        </label>
        <label>
          Password
          <input
            type="password"
            value={password}
            required
            autoComplete="current-password"
            onChange={(e) => setPassword(e.target.value)}
          />
        </label>
        <button className="main" disabled={p.busy}>
          Sign in
        </button>
      </form>
    </>
  )
}
