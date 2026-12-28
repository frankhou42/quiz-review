// The real page against the real server. The numbers are those of ACCEPTANCE.md.
import AxeBuilder from '@axe-core/playwright'
import { expect, test } from '@playwright/test'

const FRACTIONS = /^Fractions and percentages/

async function signIn(page, name = 'ada', password = `${name}-demo`) {
  await page.goto('/')
  await page.getByLabel('Name').fill(name)
  await page.getByLabel('Password').fill(password)
  await page.getByRole('button', { name: 'Sign in' }).click()
}

const start = (page, quiz = FRACTIONS) => page.getByRole('button', { name: quiz }).click()
const choose = (page, question, choice) =>
  page.getByRole('group', { name: question }).getByLabel(choice, { exact: true }).check()
const heading = (page, name) => page.getByRole('heading', { level: 1, name })

test('take a quiz, review what was missed, and retry until nothing is left', async ({ page }) => {
  await signIn(page)
  await start(page)
  await choose(page, /1\/2 \+ 1\/3/, '5/6')
  await choose(page, /15% of 80/, '8')
  await choose(page, /3\/4 ÷ 1\/2/, '1 1/2')
  await page.getByRole('button', { name: 'Submit' }).click()
  await expect(page.getByRole('status')).toHaveText(/You skipped 2 of 5 questions/) // A3
  await page.getByRole('button', { name: 'Submit anyway' }).click()

  await expect(heading(page, 'Fractions and percentages: 2 of 5 right')).toBeFocused() // F3
  const missed = page.getByRole('article')
  await expect(missed).toHaveCount(3)
  await expect(missed.nth(0)).toContainText('15% of 80') // C1
  await expect(missed.nth(0)).toContainText('Your answer✗ 8Right answer✓ 12') // F5
  await expect(missed.nth(0)).toContainText('5% is half of that')
  await expect(missed.nth(1)).toContainText('You skipped this question') // C2

  await page.getByRole('button', { name: 'Retry missed' }).click()
  await expect(heading(page, 'Fractions and percentages – missed questions')).toBeFocused()
  await expect(page.getByRole('group')).toHaveCount(3) // D1
  await choose(page, /15% of 80/, '12')
  await choose(page, /largest/, '2/5')
  await choose(page, /rises by 10%/, 'It is 1% lower.')
  await page.getByRole('button', { name: 'Submit' }).click()
  await expect(heading(page, /3 of 3 right/)).toBeVisible()
  await expect(page.getByText('You missed nothing')).toBeVisible() // C3
  await expect(page.getByRole('button', { name: 'Retry missed' })).toHaveCount(0)
  await page.getByRole('button', { name: 'All quizzes' }).click()
  await expect(heading(page, 'Quizzes')).toBeFocused()
})

test('A3 an answer can be taken back', async ({ page }) => {
  await signIn(page)
  await start(page)
  await choose(page, /15% of 80/, '12')
  await page.getByRole('button', { name: 'Clear my answer' }).click()
  await page.getByRole('button', { name: 'Submit' }).click()
  await expect(page.getByRole('status')).toHaveText(/You skipped 5 of 5/)
})

test('E1 a wrong password, then signing out', async ({ page }) => {
  await signIn(page, 'ada', 'nope')
  await expect(page.getByRole('alert')).toHaveText('The name or the password is wrong.')
  await expect(page.getByLabel('Name')).toHaveValue('ada')
  await page.getByLabel('Password').fill('ada-demo')
  await page.getByRole('button', { name: 'Sign in' }).click()
  await page.getByRole('button', { name: 'Sign out' }).click()
  await expect(heading(page, 'Sign in')).toBeVisible()
  await page.reload()
  await expect(heading(page, 'Sign in')).toBeVisible()
})

test('F2 the answers stay when submitting fails, and can be sent again', async ({ page }) => {
  await signIn(page)
  await start(page)
  for (const q of [/1\/2 \+/, /15%/, /largest/, /rises/, /÷/]) {
    await page.getByRole('group', { name: q }).getByRole('radio').nth(1).check()
  }
  await page.route('**/submit', (r) => r.abort())
  await page.getByRole('button', { name: 'Submit' }).click()
  await expect(page.getByRole('alert')).toContainText('can’t be reached')
  await expect(page.getByRole('radio', { checked: true })).toHaveCount(5)
  await page.unroute('**/submit')
  // The first try may have arrived although its answer got lost. That must not matter (B3).
  await page.route('**/submit', async (r) => {
    await r.fetch()
    await r.abort()
  }, { times: 1 })
  await page.getByRole('button', { name: 'Submit' }).click()
  await expect(page.getByRole('alert')).toBeVisible()
  await page.getByRole('button', { name: 'Submit' }).click()
  await expect(heading(page, /5 of 5 right/)).toBeVisible()
})

test('F3 everything with the keyboard alone', async ({ page }) => {
  await signIn(page)
  await expect(heading(page, 'Quizzes')).toBeFocused()
  await page.keyboard.press('Tab')
  await page.keyboard.press('Enter')
  await expect(heading(page, 'Fractions and percentages')).toBeFocused()
  for (let i = 0; i < 5; i++) {
    await page.keyboard.press('Tab')
    await page.keyboard.press('Space') // the first choice
    await page.keyboard.press('ArrowDown') // the second, which is right
    await page.keyboard.press('Tab') // over the button that clears the answer
  }
  await page.keyboard.press('Tab')
  await page.keyboard.press('Enter')
  await expect(heading(page, /5 of 5 right/)).toBeFocused()
})

for (const colorScheme of ['light', 'dark']) {
  test(`F4 no accessibility findings in any view, ${colorScheme}`, async ({ page }) => {
    await page.emulateMedia({ colorScheme })
    await page.setViewportSize({ width: 320, height: 640 })
    const check = async () => {
      const r = await new AxeBuilder({ page })
        .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'])
        .analyze()
      expect(r.violations.map((v) => `${v.id}: ${v.nodes[0].html}`)).toEqual([])
      const wide = await page.evaluate(() => document.documentElement.scrollWidth)
      expect(wide).toBeLessThanOrEqual(320)
    }
    await page.goto('/')
    await expect(heading(page, 'Sign in')).toBeVisible()
    await check()
    await signIn(page, 'ben')
    await expect(heading(page, 'Quizzes')).toBeVisible()
    await check()
    await start(page)
    await choose(page, /rises by 10%/, 'It is 10% lower.')
    await check()
    await page.getByRole('button', { name: 'Submit' }).click()
    await check()
    await page.getByRole('button', { name: 'Submit anyway' }).click()
    await expect(heading(page, /0 of 5 right/)).toBeVisible()
    await check()
  })
}
