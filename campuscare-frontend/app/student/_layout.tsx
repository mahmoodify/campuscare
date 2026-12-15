import React from 'react';
import { RequireAuth } from '@/auth/RequireAuth';
import { RoleTabs } from '@/navigation/RoleTabs';

export default function StudentLayout() {
  return (
    <RequireAuth roles={['student']}>
      <RoleTabs
        tabs={[
          { name: 'index', title: 'Report', icon: 'megaphone-outline' },
          { name: 'reports', title: 'My reports', icon: 'list-outline' },
          { name: 'alerts', title: 'Alerts', icon: 'notifications-outline', badge: true },
          { name: 'profile', title: 'Profile', icon: 'person-outline' },
        ]}
      />
    </RequireAuth>
  );
}
