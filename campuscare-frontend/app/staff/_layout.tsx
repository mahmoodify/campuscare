import React from 'react';
import { RequireAuth } from '@/auth/RequireAuth';
import { RoleTabs } from '@/navigation/RoleTabs';

export default function StaffLayout() {
  return (
    <RequireAuth roles={['staff']}>
      <RoleTabs
        tabs={[
          { name: 'index', title: 'Tasks', icon: 'construct-outline' },
          { name: 'alerts', title: 'Alerts', icon: 'notifications-outline', badge: true },
          { name: 'profile', title: 'Profile', icon: 'person-outline' },
        ]}
      />
    </RequireAuth>
  );
}
