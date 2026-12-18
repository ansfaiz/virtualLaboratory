// ─────────────────────────────────────────────────────────────────────────────
// services/index.js — Unified Service Exports
// ─────────────────────────────────────────────────────────────────────────────

export const DEMO_MODE = false

import {
  mockAuthService,
  mockUserService,
  mockBatchService,
  mockSectionService,
  mockLanguageService,
  mockAssignmentService,
  mockSubmissionService,
  mockAnalyticsService,
} from './mockService'

import apiClient from './apiClient'

const realAuthService = {
  login:  (credentials) => apiClient.post('/auth/login', credentials).then(r => r.data),
  logout: ()            => apiClient.post('/auth/logout'),
  me:     ()            => apiClient.get('/auth/me'),
}

const realCollegeService = {
  register:             (data)              => apiClient.post('/colleges/register', data),
  getApproved:          (params)            => apiClient.get('/colleges/approved', { params }),
  getPublicDepartments: (collegeId, params) => apiClient.get(`/colleges/${collegeId}/departments`, { params }),
  listRequests:         (params)            => apiClient.get('/admin/college-requests', { params }),
  getRequest:           (id)           => apiClient.get(`/admin/college-requests/${id}`),
  approveRequest:       (id)           => apiClient.put(`/admin/college-requests/${id}/approve`),
  rejectRequest:        (id, data)     => apiClient.put(`/admin/college-requests/${id}/reject`, data),
  listColleges:         (params)       => apiClient.get('/admin/colleges', { params }),
  getCollege:           (id)           => apiClient.get(`/admin/colleges/${id}`),
  suspendCollege:       (id, data)     => apiClient.put(`/admin/colleges/${id}/suspend`, data),
  activateCollege:      (id)           => apiClient.put(`/admin/colleges/${id}/activate`),
  listDeanAppointments: (id)           => apiClient.get(`/admin/colleges/${id}/dean-appointments`),
  transferDean:         (id, data)     => apiClient.put(`/admin/colleges/${id}/dean/transfer`, data),
  revokeDean:           (id)           => apiClient.put(`/admin/colleges/${id}/dean/revoke`),
  updateDeanStatus:     (userId, data) => apiClient.put(`/admin/deans/${userId}/status`, data),
  listGlobalAdmins:     ()             => apiClient.get('/admin/global-admins'),
  updateGlobalAdminStatus: (userId, data) => apiClient.put(`/admin/global-admins/${userId}/status`, data),
}

const realUserService = {
  register:         (data)     => apiClient.post('/users', data),
  getAll:           (params)   => apiClient.get('/users', { params }),
  getById:          (id)       => apiClient.get(`/users/${id}`),
  update:           (id, data) => apiClient.put(`/users/${id}`, data),
  updateMe:         (data)     => apiClient.put('/users/me', data),
  updateStatus:     (id, data) => apiClient.put(`/users/${id}/status`, data),
  delete:           (id)       => apiClient.delete(`/users/${id}`),
  resetPassword:    (id, data) => apiClient.put(`/users/${id}/password`, data),
  changeMyPassword: (data)     => apiClient.put('/users/me/password', data),
}

const realBatchService = {
  getAll:  ()           => apiClient.get('/batches'),
  getById: (id)         => apiClient.get(`/batches/${id}`),
  create:  (data)       => apiClient.post('/batches', data),
  update:  (id, data)   => apiClient.put(`/batches/${id}`, data),
  delete:  (id)         => apiClient.delete(`/batches/${id}`),
}

const realSectionService = {
  getAll:        (params)        => apiClient.get('/sections', { params }),
  getById:       (id)            => apiClient.get(`/sections/${id}`),
  create:        (data)          => apiClient.post('/sections', data),
  update:        (id, data)      => apiClient.put(`/sections/${id}`, data),
  delete:        (id)            => apiClient.delete(`/sections/${id}`),
  getStudents:   (id)            => apiClient.get(`/sections/${id}/students`),
  enrollStudent: (id, studentId) => apiClient.post(`/sections/${id}/students/${studentId}`),
  removeStudent: (id, studentId) => apiClient.delete(`/sections/${id}/students/${studentId}`),
}

const realLanguageService = {
  getAll:  ()         => apiClient.get('/languages'),
  getById: (id)       => apiClient.get(`/languages/${id}`),
  create:  (data)     => apiClient.post('/languages', data),
  update:  (id, data) => apiClient.put(`/languages/${id}`, data),
  delete:  (id)       => apiClient.delete(`/languages/${id}`),
}

const realAssignmentService = {
  getAll:            (params)        => apiClient.get('/assignments', { params }),
  getById:           (id)            => apiClient.get(`/assignments/${id}`),
  create:            (data)          => apiClient.post('/assignments', data),
  update:            (id, data)      => apiClient.put(`/assignments/${id}`, data),
  delete:            (id)            => apiClient.delete(`/assignments/${id}`),
  publish:           (id)            => apiClient.put(`/assignments/${id}/publish`),
  getForStudent:     ()              => apiClient.get('/assignments/student'),
  getSubmissions:    (id, params)    => apiClient.get(`/assignments/${id}/submissions`, { params }),
  assignToSection:   (id, sectionId) => apiClient.post(`/assignments/${id}/sections/${sectionId}`),
  removeFromSection: (id, sectionId) => apiClient.delete(`/assignments/${id}/sections/${sectionId}`),
}

const realSubmissionService = {
  getAll:  (params)   => apiClient.get('/submissions', { params }),
  getById: (id)       => apiClient.get(`/submissions/${id}`),
  submit:  (data)     => apiClient.post('/submissions', data),
  runCode: (data)     => apiClient.post('/submissions/run', data),
  grade:   (id, data) => apiClient.put(`/submissions/${id}/grade`, data),
  getMine: (params)   => apiClient.get('/submissions/my', { params }),
}

const realAnalyticsService = {
  globalAdminStats:   ()          => apiClient.get('/analytics/global-admin'),
  deanStats:          ()          => apiClient.get('/analytics/dean'),
  teacherStats:       (params)    => apiClient.get('/analytics/teacher', { params }),
  studentStats:       ()          => apiClient.get('/analytics/student'),
  sectionPerformance: (sectionId) => apiClient.get(`/analytics/sections/${sectionId}`),
}

const realDeanRegistrationService = {
  list:    (params)       => apiClient.get('/dean/registrations', { params }),
  approve: (userId, data) => apiClient.put(`/dean/registrations/${userId}/approve`, data || {}),
  reject:  (userId, data) => apiClient.put(`/dean/registrations/${userId}/reject`, data),
  purge:   (userId)       => apiClient.delete(`/dean/registrations/${userId}`),
}

const realDepartmentService = {
  list:         ()           => apiClient.get('/dean/departments'),
  create:       (data)       => apiClient.post('/dean/departments', data),
  update:       (id, data)   => apiClient.put(`/dean/departments/${id}`, data),
  updateStatus: (id, active) => apiClient.put(`/dean/departments/${id}/status`, { active }),
  delete:       (id)         => apiClient.delete(`/dean/departments/${id}`),
}

const realCoordinatorService = {
  list:     ()              => apiClient.get('/dean/coordinators'),
  appoint:  (data)          => apiClient.post('/dean/coordinators/appoint', data),
  revoke:   (id, data)      => apiClient.put(`/dean/coordinators/${id}/revoke`, data || {}),
  reassign: (batchId, data) => apiClient.put(`/dean/coordinators/batches/${batchId}/reassign`, data),
}

const realNotificationService = {
  list:        (params) => apiClient.get('/notifications', { params }),
  markRead:    (id)     => apiClient.put(`/notifications/${id}/read`),
  markAllRead: ()       => apiClient.put('/notifications/read-all'),
}

export const authService             = DEMO_MODE ? mockAuthService       : realAuthService
export const collegeService          = realCollegeService
export const userService             = DEMO_MODE ? mockUserService       : realUserService
export const batchService            = DEMO_MODE ? mockBatchService      : realBatchService
export const sectionService          = DEMO_MODE ? mockSectionService    : realSectionService
export const languageService         = DEMO_MODE ? mockLanguageService   : realLanguageService
export const assignmentService       = DEMO_MODE ? mockAssignmentService : realAssignmentService
export const submissionService       = DEMO_MODE ? mockSubmissionService : realSubmissionService
export const analyticsService        = DEMO_MODE ? mockAnalyticsService  : realAnalyticsService
export const deanRegistrationService = realDeanRegistrationService
export const departmentService       = realDepartmentService
export const coordinatorService      = realCoordinatorService
export const notificationService     = realNotificationService
