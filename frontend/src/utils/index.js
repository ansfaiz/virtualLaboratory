import { clsx } from 'clsx'
import { format, formatDistance } from 'date-fns'

// Class names utility
export const cn = (...classes) => clsx(...classes)

// Date formatting
export const formatDate = (date) => format(new Date(date), 'MMM d, yyyy')
export const formatDateTime = (date) => format(new Date(date), 'MMM d, yyyy h:mm a')
export const timeAgo = (date) => formatDistance(new Date(date), new Date(), { addSuffix: true })

// Truncate text
export const truncate = (str, n = 50) =>
  str && str.length > n ? `${str.substring(0, n)}...` : str

// Get initials from name
export const getInitials = (name = '') =>
  name.split(' ').map(p => p[0]).join('').toUpperCase().slice(0, 2)

// Role colors
export const roleColor = {
  ADMIN:       'bg-walnut-100 text-walnut-700 border border-walnut-200',
  TEACHER:     'bg-amber-100 text-amber-700 border border-amber-200',
  STUDENT:     'bg-sage-100 text-sage-700 border border-sage-200',
  Coordinator: 'bg-[#F1EBDD] text-[#40352B] border border-[#E5DCCB]',
  Deen:        'bg-rose-100 text-rose-700 border border-rose-200',
}

// Status colors
export const statusColor = {
  PENDING:   'bg-amber-100 text-amber-700 border border-amber-200',
  SUBMITTED: 'bg-walnut-100 text-walnut-700 border border-walnut-200',
  GRADED:    'bg-sage-100 text-sage-700 border border-sage-200',
  OVERDUE:   'bg-rose-100 text-rose-700 border border-rose-200',
  PUBLISHED: 'bg-sage-100 text-sage-700 border border-sage-200',
  DRAFT:     'bg-[#F1EBDD] text-[#817568] border border-[#E5DCCB]',
}

// Language icon map (for display)
export const languageIcon = {
  java: '☕',
  python: '🐍',
  javascript: '🟨',
  cpp: '⚙️',
  c: '🔷',
  typescript: '🔵',
  go: '🐹',
  rust: '🦀',
}

// Monaco language map
export const monacoLanguageMap = {
  java: 'java',
  python: 'python',
  javascript: 'javascript',
  typescript: 'typescript',
  cpp: 'cpp',
  c: 'c',
  go: 'go',
  rust: 'rust',
}

// Default code templates
export const codeTemplates = {
  java: `public class Solution {
    public static void main(String[] args) {
        // Your code here
    }
}`,
  python: `def solution():
    # Your code here
    pass

if __name__ == "__main__":
    solution()`,
  javascript: `function solution() {
    // Your code here
}

solution();`,
  cpp: `#include <iostream>
using namespace std;

int main() {
    // Your code here
    return 0;
}`,
}

// Pagination helpers
export const paginate = (items, page, perPage = 10) => {
  const start = (page - 1) * perPage
  return items.slice(start, start + perPage)
}

// Grade color
export const gradeColor = (score, max) => {
  const pct = (score / max) * 100
  if (pct >= 90) return 'text-emerald-500'
  if (pct >= 70) return 'text-amber-500'
  return 'text-rose-500'
}
