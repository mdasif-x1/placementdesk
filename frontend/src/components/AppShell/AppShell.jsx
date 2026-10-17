import { useState } from 'react';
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
} from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { useUnsavedChanges } from '../../context/UnsavedChangesContext';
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
  const navigate = useNavigate();
  const location = useLocation();
  const { user } = useAuth();
  const { hasUnsavedChanges } = useUnsavedChanges();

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
        <nav className="app-shell__nav">{renderNavigation()}</nav>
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
      </header>

      {mobileNavOpen && (
        <nav className="app-shell__mobile-nav">
          {renderNavigation()}
        </nav>
      )}

      <main className="app-shell__content">{children}</main>
    </div>
  );
}
