import { Routes, Route, Navigate } from 'react-router-dom'
import { AuthProvider } from './context/AuthContext'
import { ThemeProvider } from './context/ThemeContext'
import { ToastProvider } from './components/ui/Toast'
import ProtectedRoute from './components/layout/ProtectedRoute'
import AppShell from './components/layout/AppShell'
import ErrorBoundary from './components/layout/ErrorBoundary'
import NotFoundPage from './pages/NotFoundPage'

// Public & Auth
import LoginPage           from './pages/auth/LoginPage'
import SignupPage          from './pages/auth/SignupPage'
import PendingApprovalPage from './pages/auth/PendingApprovalPage'
import CollegeRegisterPage from './pages/auth/CollegeRegisterPage'

// Global Admin
import GlobalAdminDashboard from './pages/globalAdmin/GlobalAdminDashboard'
import CollegesReviewPage   from './pages/globalAdmin/CollegesReviewPage'
import LanguagesPage        from './pages/admin/LanguagesPage'

// Dean
import DeanDashboard         from './pages/dean/DeanDashboard'
import DeanUsersPage         from './pages/dean/DeanUsersPage'
import DeanRegistrationsPage from './pages/dean/DeanRegistrationsPage'
import DepartmentsPage       from './pages/dean/DepartmentsPage'
import CoordinatorsPage      from './pages/dean/CoordinatorsPage'
import { BatchesPage }       from './pages/admin/BatchSectionPages'

// Coordinator Shell (Stage 2 inaccessible to normal users)
import CoordinatorDashboard from './pages/coordinator/CoordinatorDashboard'

// Teacher
import TeacherDashboard     from './pages/teacher/TeacherDashboard'
import AssignmentsListPage  from './pages/teacher/AssignmentsListPage'
import CreateAssignmentPage from './pages/teacher/CreateAssignmentPage'
import SubmissionsPage      from './pages/teacher/SubmissionsPage'
import PerformancePage      from './pages/teacher/PerformancePage'

// Student
import StudentDashboard       from './pages/student/StudentDashboard'
import StudentAssignmentsPage from './pages/student/AssignmentsPage'
import CodingEnvironmentPage  from './pages/student/CodingEnvironmentPage'
import StudentSubmissionsPage from './pages/student/SubmissionsPage'
import ResultsPage            from './pages/student/ResultsPage'

export default function App() {
  return (
    <ErrorBoundary>
      <ThemeProvider>
        <AuthProvider>
          <ToastProvider>
            <Routes>
              {/* Public */}
              <Route path="/login"            element={<LoginPage />} />
              <Route path="/register"         element={<SignupPage />} />
              <Route path="/signup"           element={<Navigate to="/register" replace />} />
              <Route path="/pending-approval" element={<PendingApprovalPage />} />
              <Route path="/register/college" element={<CollegeRegisterPage />} />
              <Route path="/"                 element={<Navigate to="/login" replace />} />

              {/* Legacy /admin redirect */}
              <Route path="/admin/*" element={
                <ProtectedRoute allowedRoles={[]}>
                  <div />
                </ProtectedRoute>
              } />

              {/* ─── Global Admin ───────────────────────────────────────────── */}
              <Route path="/global-admin" element={
                <ProtectedRoute allowedRoles={['GLOBAL_ADMIN']}>
                  <ErrorBoundary>
                    <AppShell />
                  </ErrorBoundary>
                </ProtectedRoute>
              }>
                <Route index element={<GlobalAdminDashboard />} />
                <Route path="colleges"  element={<CollegesReviewPage />} />
                <Route path="languages" element={<LanguagesPage />} />
              </Route>

              {/* ─── Dean ───────────────────────────────────────────────────── */}
              <Route path="/dean" element={
                <ProtectedRoute allowedRoles={['DEAN']}>
                  <ErrorBoundary>
                    <AppShell />
                  </ErrorBoundary>
                </ProtectedRoute>
              }>
                <Route index element={<DeanDashboard />} />
                <Route path="registrations" element={<DeanRegistrationsPage />} />
                <Route path="departments"   element={<DepartmentsPage />} />
                <Route path="coordinators"  element={<CoordinatorsPage />} />
                <Route path="users"         element={<DeanUsersPage />} />
                <Route path="batches"       element={<BatchesPage />} />
              </Route>

              {/* ─── Coordinator Shell (Inaccessible in Stage 2) ────────────── */}
              <Route path="/coordinator" element={
                <ProtectedRoute requireCoordinator>
                  <ErrorBoundary>
                    <AppShell />
                  </ErrorBoundary>
                </ProtectedRoute>
              }>
                <Route index element={<CoordinatorDashboard />} />
              </Route>

              {/* ─── Teacher ────────────────────────────────────────────────── */}
              <Route path="/teacher" element={
                <ProtectedRoute allowedRoles={['TEACHER']}>
                  <ErrorBoundary>
                    <AppShell />
                  </ErrorBoundary>
                </ProtectedRoute>
              }>
                <Route index element={<TeacherDashboard />} />
                <Route path="assignments"          element={<AssignmentsListPage />} />
                <Route path="assignments/new"      element={<CreateAssignmentPage />} />
                <Route path="assignments/:id/edit" element={<CreateAssignmentPage />} />
                <Route path="submissions"          element={<SubmissionsPage />} />
                <Route path="performance"          element={<PerformancePage />} />
              </Route>

              {/* ─── Student ────────────────────────────────────────────────── */}
              <Route path="/student" element={
                <ProtectedRoute allowedRoles={['STUDENT']}>
                  <ErrorBoundary>
                    <AppShell />
                  </ErrorBoundary>
                </ProtectedRoute>
              }>
                <Route index element={<StudentDashboard />} />
                <Route path="assignments"          element={<StudentAssignmentsPage />} />
                <Route path="assignments/:id"      element={<StudentAssignmentsPage />} />
                <Route path="assignments/:id/code" element={<CodingEnvironmentPage />} />
                <Route path="submissions"          element={<StudentSubmissionsPage />} />
                <Route path="results"              element={<ResultsPage />} />
              </Route>

              {/* 404 */}
              <Route path="*" element={<NotFoundPage />} />
            </Routes>
          </ToastProvider>
        </AuthProvider>
      </ThemeProvider>
    </ErrorBoundary>
  )
}
