import { useState, useEffect } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import {
  Menu,
  X,
  LayoutDashboard,
  Users,
  Building2,
  UserRound,
  GraduationCap,
  FileText,
  ClipboardCheck,
  BriefcaseBusiness,
  Bell,
  Megaphone,
  Calendar,
  ClipboardList,
  ShieldAlert,
  Award,
} from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { useUnsavedChanges } from '../../context/UnsavedChangesContext';
import { fetchUnreadNotificationCount } from '../../api/authApi';
import NotificationCenter from '../NotificationCenter/NotificationCenter';
import './AppShell.css';

const NAV_ITEMS = [
  {
    label: 'Dashboard',
    path: '/dashboard',
    icon: LayoutDashboard,
    roles: ['STUDENT'],
  },
  {
    label: 'My profile',
    path: '/profile',
    icon: UserRound,
    roles: ['STUDENT'],
  },
   {
      label: 'My resumes',
      path: '/resumes',
      icon: FileText,
      roles: ['STUDENT'],
    },
   {
     label: 'Available drives',
     path: '/drives',
     icon: BriefcaseBusiness,
     roles: ['STUDENT'],
   },
   {
     label: 'My applications',
     path: '/applications',
     icon: ClipboardCheck,
     roles: ['STUDENT'],
   },
   {
     label: 'My schedules',
     path: '/schedules',
     icon: Calendar,
     roles: ['STUDENT'],
   },
   {
     label: 'My offers',
     path: '/offers',
     icon: Award,
     roles: ['STUDENT'],
   },
  {
    label: 'Dashboard',
    path: '/tpo/dashboard',
    icon: LayoutDashboard,
    roles: ['TPO'],
  },
  {
    label: 'Students',
    path: '/admin/students',
    icon: Users,
    roles: ['TPO'],
  },
  {
    label: 'Companies',
    path: '/tpo/companies',
    icon: Building2,
    roles: ['TPO'],
  },
    {
      label: 'Drive Drafts',
      path: '/tpo/drive-drafts',
      icon: BriefcaseBusiness,
      roles: ['TPO'],
    },
    {
      label: 'Announcements',
      path: '/tpo/announcements',
      icon: Megaphone,
      roles: ['TPO'],
    },
    {
      label: 'Scheduling',
      path: '/tpo/scheduling',
      icon: Calendar,
      roles: ['TPO'],
    },
    {
      label: 'Placement-Day Board',
      path: '/tpo/placement-day',
      icon: ClipboardList,
      roles: ['TPO'],
    },
    {
      label: 'Reliability Queue',
      path: '/tpo/failed-work',
      icon: ShieldAlert,
      roles: ['TPO'],
    },
    {
      label: 'Placement Offers',
      path: '/tpo/offers',
      icon: Award,
      roles: ['TPO'],
    },
  {
    label: 'Academic record',
    path: '/academics',
    icon: GraduationCap,
    roles: ['STUDENT'],
  },
  {
    label: 'Academic corrections',
    path: '/academic-corrections',
    icon: FileText,
    roles: ['STUDENT'],
  },
  {
    label: 'Academic review',
    path: '/admin/academics',
    icon: GraduationCap,
    roles: ['TPO'],
  },
  {
    label: 'Academic corrections',
    path: '/admin/academic-corrections',
    icon: ClipboardCheck,
    roles: ['TPO'],
  },
];

export default function AppShell({ children }) {
  const [mobileNavOpen, setMobileNavOpen] = useState(false);
  const [notificationsOpen, setNotificationsOpen] = useState(false);
  const [unreadCount, setUnreadCount] = useState(0);
  const navigate = useNavigate();
  const location = useLocation();
  const { user } = useAuth();
  const { hasUnsavedChanges } = useUnsavedChanges();

  useEffect(() => {
    if (user?.role === 'STUDENT') {
      fetchUnreadNotificationCount()
        .then((res) => setUnreadCount(res.unreadCount || 0))
        .catch(() => {});
    }
  }, [user]);

  const visibleNavItems = NAV_ITEMS.filter((item) =>
    item.roles.includes(user?.role),
  );

  function handleNavigation(path) {
    const changingPage = location.pathname !== path;

    if (
      changingPage &&
      hasUnsavedChanges &&
      !window.confirm('You have unsaved profile changes. Leave this page?')
    ) {
      return;
    }

    navigate(path);
    setMobileNavOpen(false);
  }

  function renderNavigation() {
    return visibleNavItems.map(({ label, path, icon: Icon }) => (
      <button
        key={path}
        type="button"
        className="app-shell__nav-item"
        onClick={() => handleNavigation(path)}
      >
        <Icon size={20} strokeWidth={1.75} />
        <span>{label}</span>
      </button>
    ));
  }

  return (
    <div className="app-shell">
      <aside className="app-shell__sidebar">
        <div className="app-shell__brand">PlacementDesk</div>
        <nav className="app-shell__nav">
          {renderNavigation()}
          {user?.role === 'STUDENT' && (
            <button
              type="button"
              className="app-shell__nav-item notification-nav-trigger"
              onClick={() => setNotificationsOpen(true)}
              aria-label="Open notifications"
            >
              <div className="nav-icon-wrapper">
                <Bell size={20} strokeWidth={1.75} />
                {unreadCount > 0 && <span className="nav-unread-dot" />}
              </div>
              <span>Notifications {unreadCount > 0 ? `(${unreadCount})` : ''}</span>
            </button>
          )}
        </nav>
      </aside>

      <header className="app-shell__topbar">
        <button
          type="button"
          className="app-shell__menu-btn"
          onClick={() => setMobileNavOpen((open) => !open)}
          aria-label="Toggle menu"
          aria-expanded={mobileNavOpen}
        >
          {mobileNavOpen ? <X size={22} /> : <Menu size={22} />}
        </button>

        <div className="app-shell__brand app-shell__brand--mobile">
          PlacementDesk
        </div>

        {user?.role === 'STUDENT' && (
          <button
            type="button"
            className="app-shell__bell-btn"
            onClick={() => setNotificationsOpen(true)}
            aria-label="Open notifications"
          >
            <Bell size={20} />
            {unreadCount > 0 && <span className="bell-badge">{unreadCount}</span>}
          </button>
        )}
      </header>

      {mobileNavOpen && (
        <nav className="app-shell__mobile-nav">
          {renderNavigation()}
        </nav>
      )}

      <main className="app-shell__content">{children}</main>

      {notificationsOpen && (
        <NotificationCenter
          onClose={() => {
            setNotificationsOpen(false);
            if (user?.role === 'STUDENT') {
              fetchUnreadNotificationCount()
                .then((res) => setUnreadCount(res.unreadCount || 0))
                .catch(() => {});
            }
          }}
        />
      )}
    </div>
  );
}

