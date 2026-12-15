import { lazy, Suspense } from 'react'
import { MotionConfig } from 'framer-motion'
import { BrowserRouter, Route, Routes } from 'react-router-dom'
import { ThemeProvider, useTheme } from './context/ThemeContext'
import { AuthProvider } from './context/AuthContext'
import { ToastProvider } from './context/ToastContext'
import MainLayout from './layouts/MainLayout'
import AboutPage from './pages/AboutPage'
import NotFoundPage from './pages/NotFoundPage'
import StartupSplash from './components/StartupSplash'
import ProtectedRoute from './components/ProtectedRoute'
import AIOrb from './components/AIOrb'

// Application pages load on demand so the About page stays fast.
const AuthPage = lazy(() => import('./pages/AuthPage'))
const AppLayout = lazy(() => import('./layouts/AppLayout'))
const DashboardPage = lazy(() => import('./pages/app/DashboardPage'))
const MonitoringPage = lazy(() => import('./pages/app/MonitoringPage'))
const RisksPage = lazy(() => import('./pages/app/RisksPage'))
const ImpactPage = lazy(() => import('./pages/app/ImpactPage'))
const AssistantPage = lazy(() => import('./pages/app/AssistantPage'))
const ActionCenterPage = lazy(() => import('./pages/app/ActionCenterPage'))
const ReportsPage = lazy(() => import('./pages/app/ReportsPage'))
const DataManagementPage = lazy(() => import('./pages/app/DataManagementPage'))
const UsersPage = lazy(() => import('./pages/app/UsersPage'))

const Loading = () => (
  <div className="grid min-h-[60vh] place-items-center">
    <AIOrb size={80} label="Loading" />
  </div>
)

function AppShell() {
  const { reducedMotion } = useTheme()
  return (
    // "always" removes movement from every Framer Motion animation; fades stay so content still appears.
    <MotionConfig reducedMotion={reducedMotion ? 'always' : 'never'}>
      <StartupSplash />
      <Suspense fallback={<Loading />}>
        <Routes>
          <Route element={<MainLayout />}>
            <Route index element={<AboutPage />} />
          </Route>
          <Route path="/login" element={<AuthPage mode="login" />} />
          <Route path="/signup" element={<AuthPage mode="signup" />} />
          <Route path="/app" element={<ProtectedRoute />}>
            <Route element={<AppLayout />}>
              <Route index element={<DashboardPage />} />
              <Route path="monitoring" element={<MonitoringPage />} />
              <Route path="risks" element={<RisksPage />} />
              <Route path="impact" element={<ImpactPage />} />
              <Route path="assistant" element={<AssistantPage />} />
              <Route path="actions" element={<ActionCenterPage />} />
              <Route path="reports" element={<ReportsPage />} />
              <Route path="data" element={<DataManagementPage />} />
              <Route element={<ProtectedRoute role="admin" />}>
                <Route path="users" element={<UsersPage />} />
              </Route>
              <Route path="*" element={<NotFoundPage />} />
            </Route>
          </Route>
          <Route element={<MainLayout />}>
            <Route path="*" element={<NotFoundPage />} />
          </Route>
        </Routes>
      </Suspense>
    </MotionConfig>
  )
}

export default function App() {
  return (
    <ThemeProvider>
      <AuthProvider>
        <ToastProvider>
          <BrowserRouter>
            <AppShell />
          </BrowserRouter>
        </ToastProvider>
      </AuthProvider>
    </ThemeProvider>
  )
}
