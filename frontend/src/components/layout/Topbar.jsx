import { useState, useRef, useEffect, useCallback } from 'react'
import { Bell, User, LogOut, ChevronRight, KeyRound, Menu, Building2, CheckCheck } from 'lucide-react'
import { useNavigate } from 'react-router-dom'
import { useAuth } from '../../context/useAuth'
import { Avatar, Badge } from '../ui/index.jsx'
import Modal from '../ui/Modal'
import Button from '../ui/Button'
import { Input } from '../forms'
import { useToast } from '../ui/useToast'
import { userService, notificationService } from '../../services'
import { ROLE_LABELS, hasCoordinatorAuthority, timeAgo } from '../../utils'

function useClickOutside(ref, handler) {
  useEffect(() => {
    const fn = (e) => { if (ref.current && !ref.current.contains(e.target)) handler() }
    document.addEventListener('mousedown', fn)
    return () => document.removeEventListener('mousedown', fn)
  }, [ref, handler])
}

const ROLE_BADGE = {
  GLOBAL_ADMIN: 'blue',
  DEAN:         'rose',
  TEACHER:      'amber',
  STUDENT:      'green',
}

export default function Topbar({ title, onOpenMobileMenu }) {
  const { user, logout, updateUser } = useAuth()
  const navigate   = useNavigate()
  const toast      = useToast()

  const [profileOpen, setProfileOpen]   = useState(false)
  const [notifOpen,   setNotifOpen]     = useState(false)

  const [notifications, setNotifications]   = useState([])
  const [unreadCount, setUnreadCount]       = useState(0)
  const [notifLoading, setNotifLoading]     = useState(false)
  const [notifError, setNotifError]         = useState('')

  const [editModal,     setEditModal]     = useState(false)
  const [passwordModal, setPasswordModal] = useState(false)

  const [editForm, setEditForm]       = useState({ name: '', email: '' })
  const [editLoading, setEditLoading] = useState(false)

  const [pwForm, setPwForm]     = useState({ currentPassword: '', newPassword: '', confirm: '' })
  const [pwLoading, setPwLoading] = useState(false)
  const [showPw, setShowPw]     = useState(false)

  const profileRef = useRef(null)
  const notifRef   = useRef(null)
  useClickOutside(profileRef, () => setProfileOpen(false))
  useClickOutside(notifRef,   () => setNotifOpen(false))

  const fetchNotifications = useCallback(async () => {
    setNotifLoading(true)
    setNotifError('')
    try {
      const res = await notificationService.list({ page: 0, size: 12 })
      const data = res?.data
      setNotifications(Array.isArray(data?.items) ? data.items : [])
      setUnreadCount(Number(data?.unreadCount ?? 0))
    } catch {
      setNotifError('Could not load notifications')
    } finally {
      setNotifLoading(false)
    }
  }, [])

  useEffect(() => {
    fetchNotifications()
  }, [fetchNotifications])

  const handleToggleNotifs = () => {
    const nextOpen = !notifOpen
    setNotifOpen(nextOpen)
    setProfileOpen(false)
    if (nextOpen) {
      fetchNotifications()
    }
  }

  const handleNotificationClick = async (item) => {
    if (!item.read) {
      try {
        await notificationService.markRead(item.id)
        setNotifications(prev => prev.map(n => n.id === item.id ? { ...n, read: true } : n))
        setUnreadCount(c => Math.max(0, c - 1))
      } catch {
        // Ignore silent failure on mark read before navigation
      }
    }
    setNotifOpen(false)
    if (item.actionUrl) {
      navigate(item.actionUrl)
    }
  }

  const handleMarkAllRead = async () => {
    try {
      await notificationService.markAllRead()
      setNotifications(prev => prev.map(n => ({ ...n, read: true })))
      setUnreadCount(0)
    } catch (e) {
      toast(e?.response?.data?.message || 'Could not mark notifications read', 'error')
    }
  }

  const openEditModal = () => {
    setEditForm({ name: user?.name ?? '', email: user?.email ?? '' })
    setProfileOpen(false)
    setEditModal(true)
  }

  const openPasswordModal = () => {
    setPwForm({ currentPassword: '', newPassword: '', confirm: '' })
    setProfileOpen(false)
    setPasswordModal(true)
  }

  const handleEditSubmit = async () => {
    const name = editForm.name.trim()
    const email = editForm.email.trim()
    if (!name || !email) {
      toast('Name and email are required', 'error'); return
    }
    setEditLoading(true)
    try {
      const emailChanged = email.toLowerCase() !== (user?.email ?? '').toLowerCase()
      await userService.updateMe({ name, email })
      setEditModal(false)
      if (emailChanged) {
        toast('Email updated. Please sign in again with your new email.', 'success')
        await logout()
        navigate('/login')
      } else {
        updateUser({ name, email })
        toast('Profile updated successfully!', 'success')
      }
    } catch (e) {
      toast(e?.response?.data?.message || 'Update failed', 'error')
    } finally { setEditLoading(false) }
  }

  const handlePasswordSubmit = async () => {
    if (!pwForm.currentPassword) { toast('Enter your current password', 'error'); return }
    if (!pwForm.newPassword) { toast('Enter a new password', 'error'); return }
    if (pwForm.newPassword.length < 8) { toast('Password must be at least 8 characters', 'error'); return }
    if (pwForm.newPassword !== pwForm.confirm) { toast('Passwords do not match', 'error'); return }
    setPwLoading(true)
    try {
      await userService.changeMyPassword({
        currentPassword: pwForm.currentPassword,
        newPassword: pwForm.newPassword,
      })
      setPasswordModal(false)
      toast('Password changed. Please sign in again.', 'success')
      await logout()
      navigate('/login')
    } catch (e) {
      toast(e?.response?.data?.message || 'Password change failed', 'error')
    } finally { setPwLoading(false) }
  }

  const handleLogout = async () => {
    setProfileOpen(false)
    await logout()
    navigate('/login')
  }

  const roleLabel = ROLE_LABELS[user?.role] || user?.role

  return (
    <>
      <header className="h-16 shrink-0 flex items-center gap-3 px-4 sm:px-6 bg-[#FFFEFA] border-b border-[#E5DCCB] z-30 relative">
        <button
          onClick={onOpenMobileMenu}
          className="lg:hidden p-2 -ml-1 rounded-lg hover:bg-[#F1EBDD] text-[#817568] hover:text-[#40352B] transition-colors"
          aria-label="Open navigation"
        >
          <Menu className="h-5 w-5" />
        </button>

        <div className="flex-1 min-w-0 flex items-center gap-3">
          <h1 className="font-serif text-lg sm:text-xl font-semibold text-[#40352B] truncate">
            {title}
          </h1>
          {user?.collegeName && (
            <span className="hidden sm:inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium bg-[#F1EBDD] text-[#40352B] border border-[#E5DCCB] shrink-0">
              <Building2 className="h-3 w-3 text-[#A87950]" />
              {user.collegeName}
            </span>
          )}
        </div>

        <div className="flex items-center gap-1">
          <div ref={notifRef} className="relative">
            <button
              type="button"
              aria-label="Notifications"
              onClick={handleToggleNotifs}
              className="p-2 rounded-lg hover:bg-[#F1EBDD] text-[#817568] hover:text-[#40352B] transition-colors relative">
              <Bell className="h-4 w-4" />
              {unreadCount > 0 && (
                <span className="absolute -top-0.5 -right-0.5 min-w-[16px] h-4 px-1 rounded-full bg-[#A87950] text-[#FFFEFA] text-[10px] font-bold flex items-center justify-center">
                  {unreadCount > 99 ? '99+' : unreadCount}
                </span>
              )}
            </button>

            {notifOpen && (
              <div className="absolute right-0 top-full mt-2 w-80 sm:w-96 bg-[#FFFEFA] rounded-2xl shadow-card-hover border border-[#E5DCCB] overflow-hidden animate-slide-up z-50">
                <div className="flex items-center justify-between px-4 py-3 border-b border-[#E5DCCB] bg-[#F1EBDD]/50">
                  <h3 className="text-sm font-semibold text-[#40352B]">
                    Notifications {unreadCount > 0 ? `(${unreadCount})` : ''}
                  </h3>
                  {unreadCount > 0 && (
                    <button
                      type="button"
                      onClick={handleMarkAllRead}
                      className="inline-flex items-center gap-1 text-xs font-semibold text-[#A87950] hover:underline"
                    >
                      <CheckCheck className="h-3.5 w-3.5" />
                      Mark all read
                    </button>
                  )}
                </div>

                {notifError ? (
                  <div className="py-8 px-4 text-center text-xs text-rose-600">{notifError}</div>
                ) : notifLoading && notifications.length === 0 ? (
                  <div className="py-8 px-4 text-center text-xs text-[#817568]">Loading notifications…</div>
                ) : notifications.length === 0 ? (
                  <div className="py-10 px-4 text-center">
                    <Bell className="h-6 w-6 text-[#A87950] mx-auto mb-2 opacity-70" />
                    <p className="text-sm font-medium text-[#40352B]">No notifications yet</p>
                    <p className="text-xs text-[#817568] mt-1">Updates will appear here as activity happens.</p>
                  </div>
                ) : (
                  <div className="max-h-80 overflow-y-auto divide-y divide-[#E5DCCB]/70">
                    {notifications.map(item => (
                      <button
                        key={item.id}
                        type="button"
                        onClick={() => handleNotificationClick(item)}
                        className={`w-full text-left px-4 py-3 transition-colors hover:bg-[#F7F4EC] ${
                          !item.read ? 'bg-[#F1EBDD]/35' : ''
                        }`}
                      >
                        <div className="flex items-start justify-between gap-2">
                          <p className={`text-xs font-semibold ${!item.read ? 'text-[#40352B]' : 'text-[#6F6255]'}`}>
                            {item.title}
                          </p>
                          {!item.read && (
                            <span className="w-2 h-2 rounded-full bg-[#A87950] shrink-0 mt-1" />
                          )}
                        </div>
                        <p className="text-xs text-[#817568] mt-1 leading-relaxed">{item.message}</p>
                        {item.createdAt && (
                          <p className="text-[10px] text-[#A87950] mt-1">{timeAgo(item.createdAt)}</p>
                        )}
                      </button>
                    ))}
                  </div>
                )}
              </div>
            )}
          </div>

          <div className="w-px h-6 bg-[#E5DCCB] mx-1" />

          <div ref={profileRef} className="relative">
            <button
              type="button"
              aria-label="Account menu"
              onClick={() => { setProfileOpen(v => !v); setNotifOpen(false) }}
              className={`flex items-center gap-2.5 pl-1 pr-2.5 py-1.5 rounded-xl transition-all ${
                profileOpen
                  ? 'bg-[#F1EBDD]'
                  : 'hover:bg-[#F7F4EC]'
              }`}>
              <Avatar name={user?.name} size="sm" />
              <div className="hidden md:block text-left">
                <p className="text-sm font-medium text-[#40352B] leading-none">{user?.name}</p>
                <div className="mt-1 flex items-center gap-1">
                  <Badge variant={ROLE_BADGE[user?.role] || 'default'}>
                    {roleLabel}
                  </Badge>
                  {hasCoordinatorAuthority(user) && (
                    <Badge variant="default">Coordinator</Badge>
                  )}
                </div>
              </div>
              <ChevronRight className={`h-3.5 w-3.5 text-[#817568] transition-transform hidden md:block ${profileOpen ? 'rotate-90' : ''}`} />
            </button>

            {profileOpen && (
              <div className="absolute right-0 top-full mt-2 w-64 bg-[#FFFEFA] rounded-2xl shadow-card-hover border border-[#E5DCCB] overflow-hidden animate-slide-up z-50">
                <div className="px-4 py-4 border-b border-[#E5DCCB] bg-[#F1EBDD]/60">
                  <div className="flex items-center gap-3">
                    <Avatar name={user?.name} size="md" />
                    <div className="min-w-0">
                      <p className="text-sm font-semibold text-[#40352B] truncate">{user?.name}</p>
                      <p className="text-xs text-[#817568] truncate">{user?.email}</p>
                      {user?.collegeName && (
                        <p className="text-[11px] text-[#A87950] truncate mt-0.5">{user.collegeName}</p>
                      )}
                      <div className="mt-1.5">
                        <Badge variant={ROLE_BADGE[user?.role] || 'default'}>
                          {roleLabel}
                        </Badge>
                      </div>
                    </div>
                  </div>
                </div>

                <div className="p-1.5">
                  <button onClick={openEditModal}
                    className="w-full flex items-center gap-3 px-3 py-2.5 rounded-lg text-sm text-[#40352B] hover:bg-[#F1EBDD] transition-colors text-left">
                    <div className="w-7 h-7 rounded-lg bg-walnut-50 border border-walnut-200/70 flex items-center justify-center">
                      <User className="h-3.5 w-3.5 text-walnut-600" />
                    </div>
                    <div>
                      <p className="font-medium text-sm">Edit Profile</p>
                      <p className="text-xs text-[#817568]">Update name &amp; email</p>
                    </div>
                  </button>

                  <button onClick={openPasswordModal}
                    className="w-full flex items-center gap-3 px-3 py-2.5 rounded-lg text-sm text-[#40352B] hover:bg-[#F1EBDD] transition-colors text-left">
                    <div className="w-7 h-7 rounded-lg bg-amber-50 border border-amber-200/70 flex items-center justify-center">
                      <KeyRound className="h-3.5 w-3.5 text-amber-600" />
                    </div>
                    <div>
                      <p className="font-medium text-sm">Change Password</p>
                      <p className="text-xs text-[#817568]">Update your password</p>
                    </div>
                  </button>
                </div>

                <div className="p-1.5 border-t border-[#E5DCCB]">
                  <button onClick={handleLogout}
                    className="w-full flex items-center gap-3 px-3 py-2.5 rounded-lg text-sm text-rose-600 hover:bg-rose-50 transition-colors text-left">
                    <div className="w-7 h-7 rounded-lg bg-rose-50 flex items-center justify-center">
                      <LogOut className="h-3.5 w-3.5 text-rose-500" />
                    </div>
                    <div>
                      <p className="font-medium text-sm">Sign Out</p>
                      <p className="text-xs text-rose-500/80">End your session</p>
                    </div>
                  </button>
                </div>
              </div>
            )}
          </div>
        </div>
      </header>

      <Modal open={editModal} onClose={() => setEditModal(false)}
        title="Edit Profile"
        footer={<>
          <Button variant="outline" onClick={() => setEditModal(false)}>Cancel</Button>
          <Button onClick={handleEditSubmit} loading={editLoading}>Save Changes</Button>
        </>}>
        <div className="space-y-4">
          <div className="flex items-center gap-4 p-4 rounded-xl bg-[#F1EBDD]/70 border border-[#E5DCCB]">
            <Avatar name={editForm.name || user?.name} size="lg" />
            <div>
              <p className="text-sm font-medium text-[#40352B]">{editForm.name || user?.name}</p>
              <p className="text-xs text-[#817568] mt-0.5">{editForm.email || user?.email}</p>
              <Badge variant={ROLE_BADGE[user?.role] || 'default'} className="mt-1.5">
                {roleLabel}
              </Badge>
            </div>
          </div>
          <Input label="Full Name"
            value={editForm.name}
            onChange={e => setEditForm(f => ({ ...f, name: e.target.value }))}
            placeholder="Your full name" />
          <Input label="Email Address" type="email"
            value={editForm.email}
            onChange={e => setEditForm(f => ({ ...f, email: e.target.value }))}
            placeholder="your@email.com" />
          <p className="text-xs text-[#817568]">
            Note: Changing your email will require you to log in again with the new email.
          </p>
        </div>
      </Modal>

      <Modal open={passwordModal} onClose={() => setPasswordModal(false)}
        title="Change Password"
        footer={<>
          <Button variant="outline" onClick={() => setPasswordModal(false)}>Cancel</Button>
          <Button onClick={handlePasswordSubmit} loading={pwLoading}>Update Password</Button>
        </>}>
        <div className="space-y-4">
          <Input label="Current Password" type={showPw ? 'text' : 'password'}
            value={pwForm.currentPassword}
            onChange={e => setPwForm(f => ({ ...f, currentPassword: e.target.value }))}
            placeholder="Enter current password" />
          <div className="relative">
            <Input label="New Password" type={showPw ? 'text' : 'password'}
              value={pwForm.newPassword}
              onChange={e => setPwForm(f => ({ ...f, newPassword: e.target.value }))}
              placeholder="Min. 8 characters" />
            <button type="button" onClick={() => setShowPw(v => !v)}
              className="absolute right-3 bottom-3 text-[#817568] hover:text-[#40352B] transition-colors text-xs font-medium">
              {showPw ? 'Hide' : 'Show'}
            </button>
          </div>
          <Input label="Confirm New Password" type={showPw ? 'text' : 'password'}
            value={pwForm.confirm}
            onChange={e => setPwForm(f => ({ ...f, confirm: e.target.value }))}
            placeholder="Re-enter new password" />
          {pwForm.confirm && pwForm.newPassword !== pwForm.confirm && (
            <p className="text-xs text-rose-600">Passwords do not match</p>
          )}
          {pwForm.confirm && pwForm.newPassword === pwForm.confirm && pwForm.confirm.length > 0 && (
            <p className="text-xs text-sage-600">✓ Passwords match</p>
          )}
        </div>
      </Modal>
    </>
  )
}
