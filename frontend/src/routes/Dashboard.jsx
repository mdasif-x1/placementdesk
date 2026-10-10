import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  ArrowRight,
  CheckCircle2,
  Circle,
  LogOut,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { fetchStudentProfile } from '../api/authApi';
import './Dashboard.css';

export default function Dashboard() {
  const { user, logout } = useAuth();
  const [profile, setProfile] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;

    fetchStudentProfile()
      .then((data) => {
        if (active) setProfile(data);
      })
      .catch((loadError) => {
        if (active) setError(loadError.message);
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, []);

  const nextAction = profile?.completenessChecklist?.find(
    (item) => item.required && !item.complete,
  );

  return (
    <div className="student-dashboard">
      <header className="student-dashboard__header">
        <div>
          <p className="student-dashboard__eyebrow">STUDENT WORKSPACE</p>
          <h1>
            Welcome{profile?.fullName ? `, ${profile.fullName}` : ''}
          </h1>
          <p>Keep your placement profile ready and up to date.</p>
        </div>

        <button
          className="student-dashboard__logout"
          type="button"
          onClick={logout}
        >
          <LogOut size={17} />
          <span>Log out</span>
        </button>
      </header>

      {loading && (
        <section className="student-dashboard__card" aria-live="polite">
          Loading your profile status…
        </section>
      )}

      {!loading && error && (
        <section
          className="student-dashboard__card student-dashboard__card--error"
          role="alert"
        >
          <h2>Profile status could not load</h2>
          <p>{error}</p>
          <Link to="/profile" className="student-dashboard__link">
            Open your profile <ArrowRight size={17} />
          </Link>
        </section>
      )}

      {!loading && !error && profile && (
        <section className="student-dashboard__card">
          <div className="student-dashboard__card-heading">
            <div>
              <p className="student-dashboard__eyebrow">
                NEXT INCOMPLETE ACTION
              </p>
              <h2>
                {nextAction
                  ? `Complete ${nextAction.label.toLowerCase()}`
                  : 'Profile checklist complete'}
              </h2>
            </div>

            <span className="student-dashboard__percentage">
              {profile.completenessPercentage}%
            </span>
          </div>

          <div
            className="student-dashboard__progress"
            role="progressbar"
            aria-label="Profile completeness"
            aria-valuenow={profile.completenessPercentage}
            aria-valuemin="0"
            aria-valuemax="100"
          >
            <span
              style={{ width: `${profile.completenessPercentage}%` }}
            />
          </div>

          <ul className="student-dashboard__checklist">
            {profile.completenessChecklist?.map((item) => (
              <li key={item.key}>
                {item.complete ? (
                  <CheckCircle2 size={18} aria-hidden="true" />
                ) : (
                  <Circle size={18} aria-hidden="true" />
                )}

                <span>{item.label}</span>
                {item.required && <small>Required</small>}
              </li>
            ))}
          </ul>

          <div className="student-dashboard__card-footer">
            <p>
              {profile.state === 'SUBMITTED'
                ? 'Your profile is submitted. You can update it and submit it again later.'
                : 'Save your progress as a draft. Required details must be complete before submission.'}
            </p>

            <Link to="/profile" className="student-dashboard__link">
              {nextAction ? 'Continue profile' : 'Review profile'}
              <ArrowRight size={17} />
            </Link>
          </div>
        </section>
      )}

      <section className="student-dashboard__account">
        <span>Signed in as</span>
        <strong>{user?.email}</strong>
        <span>
          Account: {user?.accountState?.replaceAll('_', ' ') ?? 'Active'}
        </span>
      </section>
    </div>
  );
}
