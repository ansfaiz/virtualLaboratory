import { NavLink } from 'react-router-dom'
import {
  LayoutDashboard, Users, BookOpen, ClipboardList,
  Code2, BarChart3, LogOut, ChevronRight,
  Layers, FileCode, Trophy, BookMarked, UsersRound, X, FlaskConical
} from 'lucide-react'
import { useAuth } from '../../context/useAuth'
import { Avatar } from '../ui/index.jsx'
import { cn } from '../../utils'

const navConfig = {
  ADMIN: [
    { section: 'Overview', items: [
      { to: '/admin', label: 'Dashboard', icon: LayoutDashboard },
    ]},
    { section: 'Management', items: [
      { to: '/admin/users', label: 'Users', icon: Users },
      { to: '/admin/batches', label: 'Batches', icon: Layers },
      { to: '/admin/sections', label: 'Sections', icon: UsersRound },
      { to: '/admin/languages', label: 'Languages', icon: Code2 },
    ]},
  ],
  TEACHER: [
    { section: 'Overview', items: [
      { to: '/teacher', label: 'Dashboard', icon: LayoutDashboard },
    ]},
    { section: 'Teaching', items: [
      { to: '/teacher/assignments', label: 'Assignments', icon: BookOpen },
      { to: '/teacher/submissions', label: 'Submissions', icon: ClipboardList },
      { to: '/teacher/performance', label: 'Performance', icon: BarChart3 },
    ]},
  ],
  STUDENT: [
    { section: 'Overview', items: [
      { to: '/student', label: 'Dashboard', icon: LayoutDashboard },
    ]},
    { section: 'Lab Work', items: [
      { to: '/student/assignments', label: 'Assignments', icon: BookMarked },
      { to: '/student/submissions', label: 'My Submissions', icon: FileCode },
      { to: '/student/results', label: 'Results', icon: Trophy },
    ]},
  ],
}

export default function Sidebar({ collapsed, onToggle, mobileOpen = false, onCloseMobile }) {
  const { user, logout } = useAuth()
  const rawRole = user?.role || 'STUDENT'
  // Coordinator and Deen use admin nav
  const role = ['Coordinator', 'Deen'].includes(rawRole) ? 'ADMIN' : rawRole
  const nav = navConfig[role] || []

  const sidebarContent = (isMobile = false) => {
    const isCompact = !isMobile && collapsed
    return (
      <div className="flex flex-col h-full">
        {/* Logo */}
        <div className="h-16 flex items-center gap-3 px-4 border-b border-[#E5DCCB] shrink-0">
          <div className="w-8 h-8 bg-[#A87950] rounded-lg flex items-center justify-center shrink-0 shadow-paper">
            <FlaskConical className="h-4 w-4 text-[#FFFEFA]" />
          </div>
          {!isCompact && (
            <div className="overflow-hidden">
              <p className="font-serif text-base font-bold text-[#40352B] leading-none">
                Virtual Lab
              </p>
              <p className="text-[11px] font-medium text-[#A87950] leading-none mt-1 tracking-wide uppercase">
                Academic Studio
              </p>
            </div>
          )}
          {isMobile ? (
            <button
              onClick={onCloseMobile}
              className="ml-auto p-1.5 rounded-md hover:bg-[#E5DCCB]/70 text-[#817568] hover:text-[#40352B] transition-colors"
              aria-label="Close navigation"
            >
              <X className="h-4 w-4" />
            </button>
          ) : (
            <button
              onClick={onToggle}
              className="ml-auto p-1 rounded-md hover:bg-[#E5DCCB]/70 text-[#817568] hover:text-[#40352B] transition-colors"
              aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
            >
              <ChevronRight className={cn('h-4 w-4 transition-transform', !collapsed && 'rotate-180')} />
            </button>
          )}
        </div>

        {/* Nav Items */}
        <nav className="flex-1 overflow-y-auto py-4 px-2.5 space-y-5">
          {nav.map(({ section, items }) => (
            <div key={section}>
              {!isCompact && (
                <p className="text-[11px] font-semibold uppercase tracking-[0.1em] text-[#817568] px-3 mb-1.5">
                  {section}
                </p>
              )}
              <ul className="space-y-0.5">
                {items.map(({ to, label, icon: Icon }) => (
                  <li key={to}>
                    <NavLink
                      to={to}
                      end={to === `/${role.toLowerCase()}`}
                      onClick={() => isMobile && onCloseMobile?.()}
                      className={({ isActive }) => cn(
                        'flex items-center gap-3 px-3 py-2.5 rounded-lg text-sm font-medium transition-all duration-150',
                        isCompact && 'justify-center px-2',
                        isActive
                          ? 'bg-[#FFFEFA] text-[#40352B] border border-[#E5DCCB] shadow-paper'
                          : 'text-[#6F6255] hover:bg-[#F7F4EC]/80 hover:text-[#40352B] border border-transparent'
                      )}
                      title={isCompact ? label : undefined}
                    >
                      {({ isActive }) => (
                        <>
                          <Icon className={cn('shrink-0 h-[18px] w-[18px]', isActive ? 'text-[#A87950]' : 'text-[#817568]')} />
                          {!isCompact && <span>{label}</span>}
                        </>
                      )}
                    </NavLink>
                  </li>
                ))}
              </ul>
            </div>
          ))}
        </nav>

        {/* User + Logout */}
        <div className="border-t border-[#E5DCCB] p-3 bg-[#F1EBDD]/70 shrink-0">
          {!isCompact ? (
            <div className="flex items-center gap-3">
              <Avatar name={user?.name} size="sm" />
              <div className="flex-1 min-w-0">
                <p className="text-sm font-medium text-[#40352B] truncate">{user?.name}</p>
                <p className="text-xs text-[#817568] truncate">{user?.email}</p>
              </div>
              <button
                type="button"
                aria-label="Logout"
                onClick={logout}
                className="p-1.5 rounded-md hover:bg-rose-50 text-[#817568] hover:text-rose-600 transition-colors"
                title="Logout"
              >
                <LogOut className="h-4 w-4" />
              </button>
            </div>
          ) : (
            <button
              type="button"
              aria-label="Logout"
              onClick={logout}
              className="w-full flex justify-center p-2 rounded-lg hover:bg-rose-50 text-[#817568] hover:text-rose-600 transition-colors"
              title="Logout"
            >
              <LogOut className="h-4 w-4" />
            </button>
          )}
        </div>
      </div>
    )
  }

  return (
    <>
      {/* Desktop Sidebar */}
      <aside className={cn(
        'hidden lg:flex h-screen flex-col bg-[#EEE8DA] border-r border-[#E5DCCB] transition-all duration-300 shrink-0',
        collapsed ? 'w-16' : 'w-64'
      )}>
        {sidebarContent(false)}
      </aside>

      {/* Mobile/Tablet Drawer */}
      {mobileOpen && (
        <div className="fixed inset-0 z-50 lg:hidden flex">
          <div
            className="fixed inset-0 bg-[#40352B]/25 backdrop-blur-[2px]"
            onClick={onCloseMobile}
          />
          <aside className="relative w-64 max-w-[80vw] h-full bg-[#EEE8DA] border-r border-[#E5DCCB] shadow-card-hover z-10 animate-fade-in">
            {sidebarContent(true)}
          </aside>
        </div>
      )}
    </>
  )
}
