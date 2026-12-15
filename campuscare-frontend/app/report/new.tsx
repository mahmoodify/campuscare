import React from 'react';
import { RequireAuth } from '@/auth/RequireAuth';
import NewReportScreen from '@/screens/NewReportScreen';

export default function NewReportRoute() {
  return (
    <RequireAuth roles={['student', 'admin']}>
      <NewReportScreen />
    </RequireAuth>
  );
}
