import type { ReactNode } from 'react'
import type { Missed, Review } from './api'
import { Heading } from './App'

export function ReviewView(p: {
  review: Review
  busy: boolean
  message: ReactNode
  onRetry: () => void
  onList: () => void
}) {
  const { missed, score, questions, title } = p.review
  return (
    <>
      <Heading>
        {title}: {score} of {questions} right
      </Heading>
      {missed.length === 0 ? (
        <p>You missed nothing. There is nothing left to review.</p>
      ) : (
        <p>
          {missed.length === 1 ? 'This is the question' : `These are the ${missed.length} questions`}{' '}
          you missed.
        </p>
      )}
      {missed.map((m) => (
        <MissedQuestion key={m.questionId} missed={m} />
      ))}
      {p.message}
      <div className="actions">
        {missed.length > 0 && (
          <button className="main" disabled={p.busy} onClick={p.onRetry}>
            Retry missed
          </button>
        )}
        <button disabled={p.busy} onClick={p.onList}>
          All quizzes
        </button>
      </div>
    </>
  )
}

function MissedQuestion({ missed: m }: { missed: Missed }) {
  const text = (place: number) => m.choices.find((c) => c.place === place)?.text
  return (
    <article>
      <h2>{m.text}</h2>
      <dl>
        <dt>Your answer</dt>
        {m.yours === null ? (
          <dd>You skipped this question</dd>
        ) : (
          <dd className="wrong">
            <span aria-hidden="true">✗ </span>
            {text(m.yours)}
          </dd>
        )}
        <dt>Right answer</dt>
        <dd className="right">
          <span aria-hidden="true">✓ </span>
          {text(m.right)}
        </dd>
        <dt>Why</dt>
        <dd>{m.explanation}</dd>
      </dl>
    </article>
  )
}
