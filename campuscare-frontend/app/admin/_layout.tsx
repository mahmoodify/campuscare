import React from 'react';
import { RequireAuth } from '@/auth/RequireAuth';
import { RoleTabs } from '@/navigation/RoleTabs';

export default function AdminLayout() {
  return (
    <RequireAuth roles={['admin']}>
      <RoleTabs
        tabs={[
          { name: 'index', title: 'Dashboard', icon: 'stats-chart-outline' },
          { name: 'reports', title: 'Reports', icon: 'list-outline' },
          { name: 'summaries', title: 'Summaries', icon: 'sparkles-outline' },
          { name: 'profile', title: 'Profile', icon: 'person-outline' },
        ]}
      />
    </RequireAuth>
  );
}
