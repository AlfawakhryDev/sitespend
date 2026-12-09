import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { SessionProvider } from '../lib/session'
import { Login } from './Auth'

function renderLogin() {
  return render(<SessionProvider><MemoryRouter><Login /></MemoryRouter></SessionProvider>)
}

describe('Login', () => {
  afterEach(() => vi.unstubAllGlobals())

  it('posts the credentials to the API', async () => {
    const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify({ token: 't', user: { fullName: 'Sara' } }), { status: 200 }))
    vi.stubGlobal('fetch', fetchMock)
    renderLogin()

    await userEvent.type(screen.getByLabelText('Email'), 'finance@sitespend.dev')
    await userEvent.type(screen.getByLabelText('Password'), 'demo1234')
    await userEvent.click(screen.getByRole('button', { name: 'Sign in' }))

    expect(fetchMock).toHaveBeenCalledWith('/api/auth/login', expect.objectContaining({ method: 'POST' }))
    expect(JSON.parse(fetchMock.mock.calls[0][1].body)).toEqual({ email: 'finance@sitespend.dev', password: 'demo1234' })
  })

  it('shows the server error when sign-in fails', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify({ message: 'Invalid email or password' }), { status: 401 })))
    renderLogin()

    await userEvent.type(screen.getByLabelText('Email'), 'x@y.dev')
    await userEvent.type(screen.getByLabelText('Password'), 'nope')
    await userEvent.click(screen.getByRole('button', { name: 'Sign in' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Invalid email or password')
  })
})
