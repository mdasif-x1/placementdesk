import { useState } from 'react';
import { Menu, X, LayoutDashboard, Users, Building2, Calendar, Bell } from 'lucide-react';
import './AppShell.css';

const NAV_ITEMS = [
  { label: 'Dashboard', icon: LayoutDashboard },
  { label: 'Students', icon: Users },
  { label: 'Drives', icon: Building2 },
  { label: 'Schedule', icon: Calendar },
  { label: 'Notifications', icon: Bell },
];

export default function AppShell({ children }) {
  const [mobileNavOpen, setMobileNavOpen] = useState(false);

  return (
    <div className="app-shell">
      <aside className="app-shell__sidebar">
        <div className="app-shell__brand">PlacementDesk</div>
        <nav className="app-shell__nav">
          {NAV_ITEMS.map(({ label, icon: Icon }) => (
            <button key={label} className="app-shell__nav-item">
              <Icon size={20} strokeWidth={1.75} />
              <span>{label}</span>
            </button>
          ))}
        </nav>
      </aside>

      <header className="app-shell__topbar">
        <button
          className="app-shell__menu-btn"
          onClick={() => setMobileNavOpen(!mobileNavOpen)}
          aria-label="Toggle menu"
        >
          {mobileNavOpen ? <X size={22} /> : <Menu size={22} />}
        </button>
        <div className="app-shell__brand app-shell__brand--mobile">PlacementDesk</div>
      </header>

      {mobileNavOpen && (
        <nav className="app-shell__mobile-nav">
          {NAV_ITEMS.map(({ label, icon: Icon }) => (
            <button key={label} className="app-shell__nav-item">
              <Icon size={20} strokeWidth={1.75} />
              <span>{label}</span>
            </button>
          ))}
        </nav>
      )}

      <main className="app-shell__content">{children}</main>
    </div>
  );
}