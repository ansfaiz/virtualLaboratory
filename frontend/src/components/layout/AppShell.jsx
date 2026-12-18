import { useState } from 'react'
import { Outlet, useLocation } from 'react-router-dom'
import Sidebar from './Sidebar'
import Topbar from './Topbar'
import { useLocalStorage } from '../../hooks'

const titleMap = {
  '/global-admin': 'Platform Overview',
  '/global-admin/colleges': 'Colleges & Registration Requests',
  '/global-admin/languages': 'Programming Languages',
  '/dean': 'Dean Overview',
  '/dean/registrations': 'Student & Teacher Registrations',
  '/dean/departments': 'College Departments',
  '/dean/coordinators': 'Batch Coordinators',
  '/dean/users': 'College User Directory',
  '/dean/batches': 'Academic Batches',
  '/coordinator': 'Coordinator Portal',
  '/teacher': 'Instructor Overview',
  '/teacher/assignments': 'Assignments',
  '/teacher/assignments/new': 'Create Assignment',
  '/teacher/submissions': 'Submissions',
  '/teacher/performance': 'Student Performance',
  '/student': 'Student Overview',
  '/student/assignments': 'Assignments',
  '/student/submissions': 'My Submissions',
  '/student/results': 'Academic Results',
}

function resolveTitle(pathname) {
  if (titleMap[pathname]) return titleMap[pathname]
  if (pathname.includes('/teacher/assignments/') && pathname.endsWith('/edit')) return 'Edit Assignment'
  if (pathname.includes('/student/assignments/') && pathname.endsWith('/code')) return 'Coding Laboratory'
  return 'Virtual Laboratory'
}

export default function AppShell() {
  const [collapsed, setCollapsed] = useLocalStorage('vlab_sidebar', false)
  const [mobileOpen, setMobileOpen] = useState(false)
  const location = useLocation()
  const title = resolveTitle(location.pathname)

  return (
    <div className="flex h-screen overflow-hidden bg-[#F7F4EC] text-[#40352B]">
      <Sidebar
        collapsed={collapsed}
        onToggle={() => setCollapsed(!collapsed)}
        mobileOpen={mobileOpen}
        onCloseMobile={() => setMobileOpen(false)}
      />
      <div className="flex-1 flex flex-col min-w-0 overflow-hidden">
        <Topbar title={title} onOpenMobileMenu={() => setMobileOpen(true)} />
        <main className="flex-1 overflow-auto bg-[#F7F4EC]">
          <div className="p-4 sm:p-6 max-w-screen-2xl mx-auto animate-fade-in">
            <Outlet />
          </div>
        </main>
      </div>
    </div>
  )
}
