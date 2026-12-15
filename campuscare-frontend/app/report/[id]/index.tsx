import React from 'react';
import { RequireAuth } from '@/auth/RequireAuth';
import ReportDetailScreen from '@/screens/ReportDetailScreen';

export default function ReportDetailRoute() {
  return (
    <RequireAuth>
      <ReportDetailScreen />
    </RequireAuth>
  );
}
