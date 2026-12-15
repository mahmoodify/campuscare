import React from 'react';
import { RequireAuth } from '@/auth/RequireAuth';
import EditReportScreen from '@/screens/EditReportScreen';

export default function EditReportRoute() {
  return (
    <RequireAuth roles={['student', 'admin']}>
      <EditReportScreen />
    </RequireAuth>
  );
}
