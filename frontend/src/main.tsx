import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router-dom'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { ApiError } from './api/client'
import { AuthProvider } from './auth/AuthProvider'
import { App } from './routes/App'
import './styles.css'

const client = new QueryClient({ defaultOptions: {
  queries: {
    staleTime: 15_000,
    retry: (count, error) => count < 1 && (!(error instanceof ApiError) || error.status === 0 || error.status >= 500),
  },
} })

createRoot(document.getElementById('root')!).render(<StrictMode>
  <QueryClientProvider client={client}>
    <BrowserRouter><AuthProvider><App /></AuthProvider></BrowserRouter>
  </QueryClientProvider>
</StrictMode>)
