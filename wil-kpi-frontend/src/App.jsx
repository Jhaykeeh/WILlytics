import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import AuthProvider from './auth/AuthProvider'
import ProtectedRoute from './auth/ProtectedRoute'
import AppShell from './components/AppShell'
import ActionPlansPage from './pages/ActionPlansPage'
import AlertsPage from './pages/AlertsPage'
import AnalyticsPage from './pages/AnalyticsPage'
import AssignedKpisPage from './pages/AssignedKpisPage'
import ChangePasswordPage from './pages/ChangePasswordPage'
import DashboardPage from './pages/DashboardPage'
import ForgotPasswordPage from './pages/ForgotPasswordPage'
import HomePage from './pages/HomePage'
import KpiBuilderPage from './pages/KpiBuilderPage'
import LoginPage from './pages/LoginPage'
import MonitoringPage from './pages/MonitoringPage'
import MyCheckinsPage from './pages/MyCheckinsPage'
import NotFoundPage from './pages/NotFoundPage'
import RecommendationsPage from './pages/RecommendationsPage'
import ResetPasswordPage from './pages/ResetPasswordPage'
import ReportsPage from './pages/ReportsPage'
import ReviewPage from './pages/ReviewPage'
import SettingsPage from './pages/SettingsPage'
import TemplatesPage from './pages/TemplatesPage'
import UnauthorizedPage from './pages/UnauthorizedPage'
import UserManagementPage from './pages/UserManagementPage'
import './App.css'

function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <Routes>
          <Route path="/" element={<Navigate to="/app" replace />} />
          <Route path="/login" element={<LoginPage />} />
          <Route path="/forgot-password" element={<ForgotPasswordPage />} />
          <Route path="/reset-password" element={<ResetPasswordPage />} />
          <Route path="/unauthorized" element={<UnauthorizedPage />} />

          <Route element={<ProtectedRoute />}>
            <Route path="/app" element={<AppShell />}>
              <Route index element={<DashboardPage />} />
              <Route path="home" element={<HomePage />} />
              <Route path="change-password" element={<ChangePasswordPage />} />

              <Route element={<ProtectedRoute roles={['ADMINISTRATOR']} />}>
                <Route path="users" element={<UserManagementPage />} />
                <Route path="kpi-builder" element={<KpiBuilderPage />} />
                <Route path="templates" element={<TemplatesPage />} />
                <Route path="review" element={<ReviewPage />} />
              </Route>

              <Route element={<ProtectedRoute roles={['KPI_OWNER']} />}>
                <Route path="my-checkins" element={<MyCheckinsPage />} />
                <Route path="assigned-kpis" element={<AssignedKpisPage />} />
              </Route>

              <Route path="monitoring" element={<MonitoringPage />} />
              <Route path="analytics" element={<AnalyticsPage />} />
              <Route path="recommendations" element={<RecommendationsPage />} />
              <Route path="action-plans" element={<ActionPlansPage />} />
              <Route path="alerts" element={<AlertsPage />} />
              <Route path="reports" element={<ReportsPage />} />
              <Route path="settings" element={<SettingsPage />} />
            </Route>
          </Route>

          <Route path="*" element={<NotFoundPage />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  )
}

export default App
