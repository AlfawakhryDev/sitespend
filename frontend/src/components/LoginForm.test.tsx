import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { LoginForm } from './LoginForm'

describe('LoginForm', () => {
  it('submits the entered credentials', async () => {
    const onLogin = vi.fn().mockResolvedValue(undefined)
    render(<LoginForm onLogin={onLogin} />)

    await userEvent.type(screen.getByLabelText('Email'), 'finance@sitespend.dev')
    await userEvent.type(screen.getByLabelText('Password'), 'demo1234')
    await userEvent.click(screen.getByRole('button', { name: 'Sign in' }))

    expect(onLogin).toHaveBeenCalledWith('finance@sitespend.dev', 'demo1234')
  })

  it('shows the server error when sign-in fails', async () => {
    const onLogin = vi.fn().mockRejectedValue(new Error('Invalid email or password'))
    render(<LoginForm onLogin={onLogin} />)

    await userEvent.type(screen.getByLabelText('Email'), 'x@y.dev')
    await userEvent.type(screen.getByLabelText('Password'), 'nope')
    await userEvent.click(screen.getByRole('button', { name: 'Sign in' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Invalid email or password')
  })
})
