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
  LogOut,
} from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { useUnsavedChanges } from '../../context/UnsavedChangesContext';
import { fetchUnreadNotificationCount } from '../../api/authApi';
import NotificationCenter from '../NotificationCenter/NotificationCenter';
import ThemeSwitcher from '../ThemeSwitcher/ThemeSwitcher';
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
  const { user, logout } = useAuth();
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

  function isItemActive(path) {
    if (location.pathname === path) return true;
    if (path !== '/' && path !== '/dashboard' && path !== '/tpo/dashboard') {
      return location.pathname.startsWith(path + '/');
    }
    return false;
  }

  function renderNavigation() {
    return visibleNavItems.map(({ label, path, icon: Icon }) => {
      const active = isItemActive(path);
      return (
        <button
          key={path}
          type="button"
          className={`app-shell__nav-item ${active ? 'app-shell__nav-item--active' : ''}`}
          aria-current={active ? 'page' : undefined}
          onClick={() => handleNavigation(path)}
        >
          <Icon size={18} strokeWidth={active ? 2.2 : 1.75} className="app-shell__nav-icon" />
          <span>{label}</span>
        </button>
      );
    });
  }

  // Public / Logged-out layout (Login, Register, Password Reset)
  if (!user) {
    return (
      <div className="app-shell app-shell--public">
        <header className="app-shell__public-header">
          <div className="app-shell__brand-group">
            <div className="app-shell__brand-badge">
              <GraduationCap size={20} strokeWidth={2.2} />
            </div>
            <div>
              <span className="app-shell__brand-title">PlacementDesk</span>
              <span className="app-shell__brand-tag">Campus Management</span>
            </div>
          </div>
          <ThemeSwitcher />
        </header>
        <main className="app-shell__content app-shell__content--public">{children}</main>
      </div>
    );
  }

  const roleLabel = user.role === 'TPO' ? 'TPO Officer' : 'Student Candidate';

  return (
    <div className="app-shell">
      <aside className="app-shell__sidebar">
        <div className="app-shell__brand">
          <div className="app-shell__brand-badge">
            <GraduationCap size={20} strokeWidth={2.2} />
          </div>
          <div className="app-shell__brand-info">
            <span className="app-shell__brand-title">PlacementDesk</span>
            <span className="app-shell__brand-tag">{roleLabel}</span>
          </div>
        </div>

        <nav className="app-shell__nav" aria-label="Main Navigation">
          <div className="app-shell__nav-section-title">Navigation</div>
          {renderNavigation()}
          {user.role === 'STUDENT' && (
            <button
              type="button"
              className="app-shell__nav-item notification-nav-trigger"
              onClick={() => setNotificationsOpen(true)}
              aria-label="Open notifications"
            >
              <div className="nav-icon-wrapper">
                <Bell size={18} strokeWidth={1.75} />
                {unreadCount > 0 && <span className="nav-unread-dot" />}
              </div>
              <span>Notifications {unreadCount > 0 ? `(${unreadCount})` : ''}</span>
            </button>
          )}
        </nav>

        <div className="app-shell__sidebar-theme">
          <ThemeSwitcher showLabel />
        </div>

        <div className="app-shell__sidebar-footer">
          <div className="app-shell__user-profile">
            <div className="app-shell__user-avatar" aria-hidden="true">
              {user.email ? user.email.charAt(0).toUpperCase() : 'U'}
            </div>
            <div className="app-shell__user-meta">
              <span className="app-shell__user-email" title={user.email}>{user.email}</span>
              <span className="app-shell__user-role">{user.role}</span>
            </div>
          </div>
          <button
            type="button"
            className="app-shell__logout-btn"
            onClick={logout}
            title="Log out"
            aria-label="Log out of application"
          >
            <LogOut size={16} />
          </button>
        </div>
      </aside>

      <header className="app-shell__topbar">
        <button
          type="button"
          className="app-shell__menu-btn"
          onClick={() => setMobileNavOpen((open) => !open)}
          aria-label="Toggle menu"
          aria-expanded={mobileNavOpen}
        >
          {mobileNavOpen ? <X size={20} /> : <Menu size={20} />}
        </button>

        <div className="app-shell__brand app-shell__brand--mobile">
          <div className="app-shell__brand-badge">
            <GraduationCap size={18} strokeWidth={2.2} />
          </div>
          <span className="app-shell__brand-title">PlacementDesk</span>
        </div>

        <div className="app-shell__topbar-actions">
          <ThemeSwitcher />
          {user.role === 'STUDENT' && (
            <button
              type="button"
              className="app-shell__bell-btn"
              onClick={() => setNotificationsOpen(true)}
              aria-label="Open notifications"
            >
              <Bell size={18} />
              {unreadCount > 0 && <span className="bell-badge">{unreadCount}</span>}
            </button>
          )}
        </div>
      </header>

      {mobileNavOpen && (
        <div className="app-shell__mobile-drawer-backdrop" onClick={() => setMobileNavOpen(false)}>
          <nav
            className="app-shell__mobile-nav"
            onClick={(e) => e.stopPropagation()}
            aria-label="Mobile Navigation"
          >
            <div className="app-shell__mobile-nav-header">
              <span className="app-shell__user-email">{user.email}</span>
              <span className="app-shell__user-role">{user.role}</span>
            </div>
            {renderNavigation()}
            <div className="app-shell__mobile-theme">
              <ThemeSwitcher showLabel />
            </div>
            <button
              type="button"
              className="app-shell__nav-item app-shell__nav-item--logout"
              onClick={logout}
            >
              <LogOut size={18} />
              <span>Log out</span>
            </button>
          </nav>
        </div>
      )}

      <main className="app-shell__content">{children}</main>

      {notificationsOpen && (
        <NotificationCenter
          onClose={() => {
            setNotificationsOpen(false);
            if (user.role === 'STUDENT') {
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
