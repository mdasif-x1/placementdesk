import { Sun, Moon } from 'lucide-react';
import { useTheme } from '../../hooks/useTheme';
import './ThemeSwitcher.css';

export default function ThemeSwitcher({ showLabel = false, className = '' }) {
  const { theme, toggleTheme } = useTheme();
  const isDark = theme === 'dark';
  const label = isDark ? 'Switch to light mode' : 'Switch to dark mode';
  const statusText = isDark ? 'Dark Mode' : 'Light Mode';

  return (
    <button
      type="button"
      className={`theme-switcher ${showLabel ? 'theme-switcher--labeled' : ''} ${className}`}
      onClick={toggleTheme}
      aria-label={label}
      title={label}
    >
      <span className="theme-switcher__icon-wrapper" aria-hidden="true">
        {isDark ? (
          <Sun size={17} className="theme-switcher__icon theme-switcher__icon--sun" />
        ) : (
          <Moon size={17} className="theme-switcher__icon theme-switcher__icon--moon" />
        )}
      </span>
      {showLabel && (
        <span className="theme-switcher__label">{statusText}</span>
      )}
    </button>
  );
}
