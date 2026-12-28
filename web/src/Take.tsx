import { useState, type ReactNode } from 'react'
import type { Attempt } from './api'
import { Heading } from './App'

export function Take(p: {
  attempt: Attempt
  busy: boolean
  message: ReactNode
  onSubmit: (answers: { questionId: number; choice: number | null }[]) => void
}) {
  const [chosen, setChosen] = useState<Record<number, number>>({})
  const [confirming, setConfirming] = useState(false)
  const { questions } = p.attempt
  const skipped = questions.filter((q) => chosen[q.id] === undefined).length

  function choose(question: number, choice: number | undefined) {
    setConfirming(false)
    setChosen((all) => {
      const next = { ...all }
      if (choice === undefined) delete next[question]
      else next[question] = choice
      return next
    })
  }

  return (
    <>
      <Heading>
        {p.attempt.title}
        {p.attempt.retryOf !== null && ' – missed questions'}
      </Heading>
      <form
        onSubmit={(e) => {
          e.preventDefault()
          if (skipped > 0 && !confirming) setConfirming(true)
          else p.onSubmit(questions.map((q) => ({ questionId: q.id, choice: chosen[q.id] ?? null })))
        }}
      >
        {questions.map((q, i) => (
          <fieldset key={q.id} disabled={p.busy}>
            <legend>
              {i + 1}. {q.text}
            </legend>
            {q.choices.map((c) => (
              <label key={c.place} className="choice">
                <input
                  type="radio"
                  name={`q${q.id}`}
                  checked={chosen[q.id] === c.place}
                  onChange={() => choose(q.id, c.place)}
                />
                <span>{c.text}</span>
              </label>
            ))}
            {chosen[q.id] !== undefined && (
              <button type="button" className="small" onClick={() => choose(q.id, undefined)}>
                Clear my answer
              </button>
            )}
          </fieldset>
        ))}
        {p.message}
        <p role="status">
          {confirming &&
            `You skipped ${skipped} of ${questions.length} questions. Skipped questions count as wrong.`}
        </p>
        <button className="main" disabled={p.busy}>
          {confirming ? 'Submit anyway' : 'Submit'}
        </button>
      </form>
    </>
  )
}
