import { Activity, Bot, ClipboardCheck, Database, FileBarChart, Gauge, IndianRupee, Radar, Users } from 'lucide-react'

export const APP_NAV = [
  { to: '/app', label: 'Dashboard', icon: Gauge, end: true },
  { to: '/app/monitoring', label: 'Factory Monitoring', icon: Activity },
  { to: '/app/risks', label: 'AI Risk Detection', icon: Radar },
  { to: '/app/impact', label: 'Business Impact', icon: IndianRupee },
  { to: '/app/assistant', label: 'AI Recommendations', icon: Bot },
  { to: '/app/actions', label: 'Action Center', icon: ClipboardCheck },
  { to: '/app/reports', label: 'Reports & History', icon: FileBarChart },
  { to: '/app/data', label: 'Data Management', icon: Database },
  { to: '/app/users', label: 'Users & Roles', icon: Users, role: 'admin' },
]
