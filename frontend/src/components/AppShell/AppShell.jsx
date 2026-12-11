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
  HelpCircle,
  LogOut,
} from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { useUnsavedChanges } from '../../context/UnsavedChangesContext';
import { fetchUnreadNotificationCount } from '../../api/authApi';
import NotificationCenter from '../NotificationCenter/NotificationCenter';
import BrandLogo from '../Brand/BrandLogo';
import ThemeSwitcher from '../ThemeSwitcher/ThemeSwitcher';
import ConfirmDialog from '../ConfirmDialog/ConfirmDialog';
import './AppShell.css';

const NAV_ITEMS = [
  // Student items
  {
    label: 'Dashboard',
    path: '/dashboard',
    icon: LayoutDashboard,
    roles: ['STUDENT'],
    group: 'Overview',
  },
  {
    label: 'My profile',
    path: '/profile',
    icon: UserRound,
    roles: ['STUDENT'],
    group: 'Overview',
  },
  {
    label: 'Available drives',
    path: '/drives',
    icon: BriefcaseBusiness,
    roles: ['STUDENT'],
    group: 'Placements',
  },
  {
    label: 'My applications',
    path: '/applications',
    icon: ClipboardCheck,
    roles: ['STUDENT'],
    group: 'Placements',
  },
  {
    label: 'My schedules',
    path: '/schedules',
    icon: Calendar,
    roles: ['STUDENT'],
    group: 'Placements',
  },
  {
    label: 'My offers',
    path: '/offers',
    icon: Award,
    roles: ['STUDENT'],
    group: 'Placements',
  },
  {
    label: 'My resumes',
    path: '/resumes',
    icon: FileText,
    roles: ['STUDENT'],
    group: 'Placements',
  },
  {
    label: 'Academic record',
    path: '/academics',
    icon: GraduationCap,
    roles: ['STUDENT'],
    group: 'Academics',
  },
  {
    label: 'Academic corrections',
    path: '/academic-corrections',
    icon: FileText,
    roles: ['STUDENT'],
    group: 'Academics',
  },

  // TPO items
  {
    label: 'Dashboard',
    path: '/tpo/dashboard',
    icon: LayoutDashboard,
    roles: ['TPO'],
    group: 'Overview',
  },
  {
    label: 'Companies',
    path: '/tpo/companies',
    icon: Building2,
    roles: ['TPO'],
    group: 'Recruitment',
  },
  {
    label: 'Drive Drafts',
    path: '/tpo/drive-drafts',
    icon: BriefcaseBusiness,
    roles: ['TPO'],
    group: 'Recruitment',
  },
  {
    label: 'Scheduling',
    path: '/tpo/scheduling',
    icon: Calendar,
    roles: ['TPO'],
    group: 'Recruitment',
  },
  {
    label: 'Placement-Day Board',
    path: '/tpo/placement-day',
    icon: ClipboardList,
    roles: ['TPO'],
    group: 'Recruitment',
  },
  {
    label: 'Placement Offers',
    path: '/tpo/offers',
    icon: Award,
    roles: ['TPO'],
    group: 'Recruitment',
  },
  {
    label: 'Students',
    path: '/admin/students',
    icon: Users,
    roles: ['TPO'],
    group: 'Students & Records',
  },
  {
    label: 'Academic review',
    path: '/admin/academics',
    icon: GraduationCap,
    roles: ['TPO'],
    group: 'Students & Records',
  },
  {
    label: 'Academic corrections',
    path: '/admin/academic-corrections',
    icon: ClipboardCheck,
    roles: ['TPO'],
    group: 'Students & Records',
  },
  {
    label: 'Announcements',
    path: '/tpo/announcements',
    icon: Megaphone,
    roles: ['TPO'],
    group: 'Operations',
  },
  {
    label: 'Reliability Queue',
    path: '/tpo/failed-work',
    icon: ShieldAlert,
    roles: ['TPO'],
    group: 'Operations',
  },
  {
    label: 'How It Works',
    path: '/about',
    icon: HelpCircle,
    roles: ['STUDENT', 'TPO'],
    group: 'Platform',
  },
];

export default function AppShell({ children }) {
  const [mobileNavOpen, setMobileNavOpen] = useState(false);
  const [notificationsOpen, setNotificationsOpen] = useState(false);
  const [unreadCount, setUnreadCount] = useState(0);
  const [pendingNavPath, setPendingNavPath] = useState(null);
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

    if (changingPage && hasUnsavedChanges) {
      setPendingNavPath(path);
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
    const groups = [];
    visibleNavItems.forEach((item) => {
      const gName = item.group || 'Navigation';
      let groupObj = groups.find((g) => g.name === gName);
      if (!groupObj) {
        groupObj = { name: gName, items: [] };
        groups.push(groupObj);
      }
      groupObj.items.push(item);
    });

    return groups.map((group) => (
      <div key={group.name} className="app-shell__nav-group">
        <div className="app-shell__nav-section-title">{group.name}</div>
        <div className="app-shell__nav-group-items">
          {group.items.map(({ label, path, icon: Icon }) => {
            const active = isItemActive(path);
            return (
              <button
                key={path}
                type="button"
                className={`app-shell__nav-item ${active ? 'app-shell__nav-item--active' : ''}`}
                aria-current={active ? 'page' : undefined}
                onClick={() => handleNavigation(path)}
              >
                <Icon size={16} strokeWidth={active ? 2.2 : 1.75} className="app-shell__nav-icon" />
                <span className="app-shell__nav-label">{label}</span>
              </button>
            );
          })}
        </div>
      </div>
    ));
  }

  // Public / Logged-out layout (Login, Register, Password Reset, About)
  if (!user) {
    const isAboutPage = location.pathname === '/about';

    return (
      <div className={`app-shell app-shell--public ${isAboutPage ? 'app-shell--public-about' : ''}`}>
        {!isAboutPage && (
          <header className="app-shell__public-header">
            <div className="app-shell__public-brand-group">
              <BrandLogo variant="full" size="md" roleTag="Placement & Career Platform" />
            </div>
          </header>
        )}
        <main className={`app-shell__content app-shell__content--public ${isAboutPage ? 'app-shell__content--about' : ''}`}>
          {!isAboutPage && (
            <nav className="app-shell__public-nav" aria-label="Public navigation">
              <button
                type="button"
                className="app-shell__public-nav-link"
                onClick={() => navigate('/about')}
              >
                How It Works
              </button>
            </nav>
          )}
          {children}
        </main>
      </div>
    );
  }

  const roleLabel = user.role === 'TPO' ? 'TPO Workspace' : 'Student Portal';

  return (
    <div className="app-shell">
      <aside className="app-shell__sidebar">
        <div className="app-shell__brand">
          <BrandLogo variant="full" size="md" roleTag={roleLabel} />
        </div>

        <nav className="app-shell__nav" aria-label="Main Navigation">
          {renderNavigation()}
          {user.role === 'STUDENT' && (
            <div className="app-shell__nav-group app-shell__nav-group--system">
              <button
                type="button"
                className="app-shell__nav-item notification-nav-trigger"
                onClick={() => setNotificationsOpen(true)}
                aria-label="Open notifications"
              >
                <div className="nav-icon-wrapper">
                  <Bell size={16} strokeWidth={1.75} className="app-shell__nav-icon" />
                  {unreadCount > 0 && <span className="nav-unread-dot" />}
                </div>
                <span className="app-shell__nav-label">
                  Notifications {unreadCount > 0 ? `(${unreadCount})` : ''}
                </span>
              </button>
            </div>
          )}
        </nav>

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
          <div className="app-shell__footer-actions">
            <ThemeSwitcher />
            <button
              type="button"
              className="app-shell__logout-btn"
              onClick={logout}
              title="Log out"
              aria-label="Log out of application"
            >
              <LogOut size={15} />
            </button>
          </div>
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
          {mobileNavOpen ? <X size={18} /> : <Menu size={18} />}
        </button>

        <div className="app-shell__brand app-shell__brand--mobile">
          <BrandLogo variant="full" size="sm" />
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
              <Bell size={17} />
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
              <div className="app-shell__user-profile">
                <div className="app-shell__user-avatar" aria-hidden="true">
                  {user.email ? user.email.charAt(0).toUpperCase() : 'U'}
                </div>
                <div className="app-shell__user-meta">
                  <span className="app-shell__user-email">{user.email}</span>
                  <span className="app-shell__user-role">{user.role}</span>
                </div>
              </div>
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
              <LogOut size={16} />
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

      <ConfirmDialog
        isOpen={Boolean(pendingNavPath)}
        title="Unsaved Changes"
        message="You have unsaved changes that will be lost if you leave this page. Are you sure you want to proceed?"
        confirmLabel="Leave Page"
        cancelLabel="Stay on Page"
        isDestructive
        onConfirm={() => {
          const next = pendingNavPath;
          setPendingNavPath(null);
          navigate(next);
          setMobileNavOpen(false);
        }}
        onCancel={() => setPendingNavPath(null)}
      />
    </div>
  );
}
