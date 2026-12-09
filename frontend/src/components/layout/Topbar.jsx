import { useState, useRef, useEffect } from 'react'
import { Bell, User, LogOut, ChevronRight, KeyRound, Menu } from 'lucide-react'
import { useNavigate } from 'react-router-dom'
import { useAuth } from '../../context/useAuth'
import { Avatar, Badge } from '../ui/index.jsx'
import Modal from '../ui/Modal'
import Button from '../ui/Button'
import { Input } from '../forms'
import { useToast } from '../ui/useToast'
import { userService } from '../../services'

// ─── Helpers ──────────────────────────────────────────────────────────────────
function useClickOutside(ref, handler) {
  useEffect(() => {
    const fn = (e) => { if (ref.current && !ref.current.contains(e.target)) handler() }
    document.addEventListener('mousedown', fn)
    return () => document.removeEventListener('mousedown', fn)
  }, [ref, handler])
}

const ROLE_LABEL = {
  ADMIN: 'Administrator', TEACHER: 'Instructor', STUDENT: 'Student',
}
const ROLE_BADGE = {
  ADMIN: 'blue', TEACHER: 'amber', STUDENT: 'green',
}

// ─── Component ────────────────────────────────────────────────────────────────
export default function Topbar({ title, onOpenMobileMenu }) {
  const { user, logout, updateUser } = useAuth()
  const navigate   = useNavigate()
  const toast      = useToast()

  // Dropdown states
  const [profileOpen, setProfileOpen]   = useState(false)
  const [notifOpen,   setNotifOpen]     = useState(false)

  // Modals
  const [editModal,     setEditModal]     = useState(false)
  const [passwordModal, setPasswordModal] = useState(false)

  // Edit profile form
  const [editForm, setEditForm]   = useState({ name: '', email: '' })
  const [editLoading, setEditLoading] = useState(false)

  // Change password form
  const [pwForm, setPwForm]     = useState({ currentPassword: '', newPassword: '', confirm: '' })
  const [pwLoading, setPwLoading] = useState(false)
  const [showPw, setShowPw]     = useState(false)

  // Refs for click-outside
  const profileRef = useRef(null)
  const notifRef   = useRef(null)
  useClickOutside(profileRef, () => setProfileOpen(false))
  useClickOutside(notifRef,   () => setNotifOpen(false))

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

  // PUT /api/users/me { name, email }
  const handleEditSubmit = async () => {
    const name = editForm.name.trim()
    const email = editForm.email.trim()
    if (!name || !email) {
      toast('Name and email are required', 'error'); return
    }
    setEditLoading(true)
    try {
      const emailChanged = email !== (user?.email ?? '')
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

  // PUT /api/users/me/password { currentPassword, newPassword }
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

  return (
    <>
      <header className="h-16 shrink-0 flex items-center gap-3 px-4 sm:px-6 bg-[#FFFEFA] border-b border-[#E5DCCB] z-30 relative">

        {/* Mobile menu button */}
        <button
          onClick={onOpenMobileMenu}
          className="lg:hidden p-2 -ml-1 rounded-lg hover:bg-[#F1EBDD] text-[#817568] hover:text-[#40352B] transition-colors"
          aria-label="Open navigation"
        >
          <Menu className="h-5 w-5" />
        </button>

        {/* Page Title */}
        <div className="flex-1 min-w-0">
          <h1 className="font-serif text-lg sm:text-xl font-semibold text-[#40352B] truncate">
            {title}
          </h1>
        </div>

        <div className="flex items-center gap-1">

          {/* ── Notifications ── */}
          <div ref={notifRef} className="relative">
            <button
              type="button"
              aria-label="Notifications"
              onClick={() => { setNotifOpen(v => !v); setProfileOpen(false) }}
              className="p-2 rounded-lg hover:bg-[#F1EBDD] text-[#817568] hover:text-[#40352B] transition-colors relative">
              <Bell className="h-4 w-4" />
            </button>

            {/* Notification Panel */}
            {notifOpen && (
              <div className="absolute right-0 top-full mt-2 w-80 bg-[#FFFEFA] rounded-2xl shadow-card-hover border border-[#E5DCCB] overflow-hidden animate-slide-up z-50">
                <div className="flex items-center justify-between px-4 py-3 border-b border-[#E5DCCB] bg-[#F1EBDD]/50">
                  <h3 className="text-sm font-semibold text-[#40352B]">Notifications</h3>
                </div>
                <div className="py-10 px-4 text-center">
                  <Bell className="h-6 w-6 text-[#A87950] mx-auto mb-2 opacity-70" />
                  <p className="text-sm font-medium text-[#40352B]">No notifications yet</p>
                  <p className="text-xs text-[#817568] mt-1">Updates will appear here once notifications are enabled.</p>
                </div>
              </div>
            )}
          </div>

          {/* Divider */}
          <div className="w-px h-6 bg-[#E5DCCB] mx-1" />

          {/* ── Profile Dropdown ── */}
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
                <div className="mt-1">
                  <Badge variant={ROLE_BADGE[user?.role] || 'default'}>
                    {ROLE_LABEL[user?.role] || user?.role}
                  </Badge>
                </div>
              </div>
              <ChevronRight className={`h-3.5 w-3.5 text-[#817568] transition-transform hidden md:block ${profileOpen ? 'rotate-90' : ''}`} />
            </button>

            {/* Profile Dropdown Menu */}
            {profileOpen && (
              <div className="absolute right-0 top-full mt-2 w-64 bg-[#FFFEFA] rounded-2xl shadow-card-hover border border-[#E5DCCB] overflow-hidden animate-slide-up z-50">

                {/* User card */}
                <div className="px-4 py-4 border-b border-[#E5DCCB] bg-[#F1EBDD]/60">
                  <div className="flex items-center gap-3">
                    <Avatar name={user?.name} size="md" />
                    <div className="min-w-0">
                      <p className="text-sm font-semibold text-[#40352B] truncate">{user?.name}</p>
                      <p className="text-xs text-[#817568] truncate">{user?.email}</p>
                      <div className="mt-1.5">
                        <Badge variant={ROLE_BADGE[user?.role] || 'default'}>
                          {ROLE_LABEL[user?.role] || user?.role}
                        </Badge>
                      </div>
                    </div>
                  </div>
                </div>

                {/* Menu items */}
                <div className="p-1.5">
                  <button onClick={openEditModal}
                    className="w-full flex items-center gap-3 px-3 py-2.5 rounded-lg text-sm text-[#40352B] hover:bg-[#F1EBDD] transition-colors text-left">
                    <div className="w-7 h-7 rounded-lg bg-walnut-50 border border-walnut-200/70 flex items-center justify-center">
                      <User className="h-3.5 w-3.5 text-walnut-600" />
                    </div>
                    <div>
                      <p className="font-medium text-sm">Edit Profile</p>
                      <p className="text-xs text-[#817568]">Update name & email</p>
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

                {/* Logout */}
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

      {/* ── Edit Profile Modal ── */}
      <Modal open={editModal} onClose={() => setEditModal(false)}
        title="Edit Profile"
        footer={<>
          <Button variant="outline" onClick={() => setEditModal(false)}>Cancel</Button>
          <Button onClick={handleEditSubmit} loading={editLoading}>Save Changes</Button>
        </>}>
        <div className="space-y-4">
          {/* Avatar preview */}
          <div className="flex items-center gap-4 p-4 rounded-xl bg-[#F1EBDD]/70 border border-[#E5DCCB]">
            <Avatar name={editForm.name || user?.name} size="lg" />
            <div>
              <p className="text-sm font-medium text-[#40352B]">{editForm.name || user?.name}</p>
              <p className="text-xs text-[#817568] mt-0.5">{editForm.email || user?.email}</p>
              <Badge variant={ROLE_BADGE[user?.role] || 'default'} className="mt-1.5">
                {ROLE_LABEL[user?.role] || user?.role}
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

      {/* ── Change Password Modal ── */}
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
