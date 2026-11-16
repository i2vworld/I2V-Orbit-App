import { Outlet } from 'react-router-dom'
import AttendanceTabs from '../components/AttendanceTabs'
import PageHeader from '../components/PageHeader'

export default function AttendanceLayout() {
  return (
    <>
      <PageHeader eyebrow="Field operations" title="Attendance" />
      <AttendanceTabs />
      <Outlet />
    </>
  )
}
