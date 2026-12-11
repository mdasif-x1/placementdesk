import { useState } from 'react';
import { Link } from 'react-router-dom';
import {
  GraduationCap,
  BriefcaseBusiness,
  Building2,
  Calendar,
  Award,
  ShieldCheck,
  ArrowRight,
  Clock,
  Layers,
  ChevronDown,
  ChevronUp,
  FileCheck,
  Filter,
  Check,
  Compass,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import BrandLogo from '../components/Brand/BrandLogo';
import './AboutPage.css';

const STUDENT_CAPABILITIES = [
  {
    title: '4-Card Complete Profile',
    desc: 'Maintain personal details, verified academics, career preferences, and identity verification in one unified placement record.',
  },
  {
    title: 'Dual Academic Verification',
    desc: 'Access college-verified transcripts and submit evidence-backed academic correction requests if your grade card has discrepancies.',
  },
  {
    title: 'Multi-Resume Vault',
    desc: 'Upload PDF resumes (up to 5 MB), maintain full version history, designate an active master version, and freeze snapshots upon drive application.',
  },
  {
    title: 'Criteria-Based Eligibility Validation',
    desc: 'Transparent indicators display whether you qualify for a drive based on branch rules, CGPA thresholds, and backlog limits.',
  },
  {
    title: 'One-Click Applications',
    desc: 'Apply directly to open placement tracks with your selected resume version without repeating basic details.',
  },
  {
    title: 'Multi-Round Selection Tracking',
    desc: 'Track your application status as you advance through online assessments, technical interviews, and HR discussions.',
  },
  {
    title: 'Interview Schedules & Venue Details',
    desc: 'View clash-free interview allocations detailing reporting times (Asia/Kolkata timezone), interview panels, and physical venues.',
  },
  {
    title: 'Formal Offer Management',
    desc: 'Review official campus placement offers with salary packages (CTC) and response deadlines, and formally accept or decline.',
  },
];

const TPO_CAPABILITIES = [
  {
    title: 'Student & Academic Approvals',
    desc: 'Review student onboarding registrations, verify institutional marks, and adjudicate student academic correction requests.',
  },
  {
    title: 'Company & Drive Pipelines',
    desc: 'Create company profiles, specify CTC packages, configure cutoff criteria (CGPA, branches, backlogs), and set deadlines.',
  },
  {
    title: 'Multi-Round Selection Funnels',
    desc: 'Configure recruitment stages (Online Assessments, Technical Interviews, HR) with custom cutoff criteria and advancement rules.',
  },
  {
    title: 'Applicant Screening & Shortlisting',
    desc: 'Filter candidate pools by verified credentials and advance or eliminate applicants per recruitment round.',
  },
  {
    title: 'Clash-Free Interview Scheduling',
    desc: 'Assign interview rooms, panel interviewers, and time slots with automated conflict detection and draft version publishing.',
  },
  {
    title: 'Placement-Day Operations Board',
    desc: 'Monitor candidate attendance, panel allocations, and candidate round transitions from an operational dashboard.',
  },
  {
    title: 'Offer Issuance & Conversion Tracking',
    desc: 'Issue formal campus placement offers with compensation CTC details and expiration countdowns, tracking conversion rates.',
  },
  {
    title: 'Reliability Queue (Failed Work)',
    desc: 'Audit asynchronous background tasks, inspect failure logs, and trigger retries for recoverable dispatch or scheduling operations.',
  },
];

const WORKFLOW_STEPS = [
  {
    number: '01',
    title: 'Profile & Verification',
    badge: 'Student & TPO',
    desc: 'Students complete their 4-card profile. TPOs verify academic records and approve accounts.',
    icon: GraduationCap,
  },
  {
    number: '02',
    title: 'Drive Publishing',
    badge: 'TPO Action',
    desc: 'TPOs configure company profiles, salary CTC packages, permissible branches, minimum CGPAs, backlog caps, and application deadlines.',
    icon: Building2,
  },
  {
    number: '03',
    title: 'Eligibility & Application',
    badge: 'Student Action',
    desc: 'Platform enforces eligibility criteria. Students discover eligible drives and apply using their preferred resume.',
    icon: BriefcaseBusiness,
  },
  {
    number: '04',
    title: 'Multi-Round Selection',
    badge: 'Recruitment Funnel',
    desc: 'Candidates progress through structured rounds (Assessments, Technical, HR). TPOs evaluate and shortlist qualified students per stage.',
    icon: Filter,
  },
  {
    number: '05',
    title: 'Interview Scheduling',
    badge: 'TPO & Student',
    desc: 'TPOs allocate interview rooms, panels, and time slots. Students receive clash-free schedules with venue details in campus time.',
    icon: Calendar,
  },
  {
    number: '06',
    title: 'Offer Release & Acceptance',
    badge: 'Formal Decision',
    desc: 'TPOs issue formal job offers with CTC and deadline details. Candidates review and formally Accept or Decline before expiration.',
    icon: Award,
  },
];

const PLATFORM_PILLARS = [
  {
    icon: ShieldCheck,
    title: 'Institution-Verified Academics',
    desc: 'Official institutional records govern drive qualification. Discrepancies are reconciled via evidence-backed correction workflows approved by the placement cell.',
  },
  {
    icon: FileCheck,
    title: 'Automated Eligibility Rules',
    desc: 'Eliminates manual screening errors. CGPA thresholds, allowable backlogs, and branch criteria are evaluated deterministically before allowing candidate submissions.',
  },
  {
    icon: Clock,
    title: 'Time-Zone Synchronized',
    desc: 'All interview allocations, application deadlines, and offer expiration countdowns operate consistently on campus standard time (Asia/Kolkata).',
  },
  {
    icon: Layers,
    title: 'Operational Resilience',
    desc: 'Asynchronous event handling, decoupled notification queues, and dedicated dead-letter auditing provide resilient, reliable processing even under heavy placement-day traffic.',
  },
];

const FAQS = [
  {
    question: 'What happens after a student registers, and how do accounts get verified?',
    answer:
      'After completing registration, students can immediately sign in to complete their profile, review preferences, and upload resumes. The Placement Office reviews new candidate registrations and verifies institutional records before students can apply for active drives. This ensures every student\'s eligibility is validated before participation.',
  },
  {
    question: 'How is candidate eligibility calculated for campus recruitment drives?',
    answer:
      'PlacementDesk automatically checks your verified institutional records against each drive\'s specific criteria: minimum CGPA cutoffs, permissible branches, graduation batch year, and maximum allowed active backlogs. If any requirement is not met, the application button clearly explains why you are not eligible.',
  },
  {
    question: 'What if my academic CGPA or backlog count is incorrect on my profile?',
    answer:
      'Student profile marks reflect the official institutional record verified by your college. If your latest grade card differs from what is displayed, you can submit a correction request with supporting proof under "Academic corrections". The Placement Office reviews your document and updates the official baseline upon approval.',
  },
  {
    question: 'Can I upload multiple resumes, and what are the file limits?',
    answer:
      'Yes. Students can upload and maintain up to 3 PDF resumes (up to 5 MB each) within the "My resumes" section. You can designate your active master resume, and each drive application freezes a permanent snapshot of the version you applied with.',
  },
  {
    question: 'How are interview rounds and schedules communicated to candidates?',
    answer:
      'When shortlisted for a round (Online Assessment, Technical, or HR), the TPO team publishes clash-free interview allocations. These include reporting times in campus standard time (Asia/Kolkata), panel assignments, and physical venues or virtual links. You can view all confirmed rounds under "My schedules" in list or calendar view.',
  },
  {
    question: 'What happens when a company issues a placement offer?',
    answer:
      'When an offer is extended, it appears under "My offers" detailing the job designation, annual CTC compensation package, joining location, and formal response deadline. Candidates can formally Accept or Decline the offer directly through the portal before the expiration deadline.',
  },
  {
    question: 'How does PlacementDesk maintain operational reliability during peak recruitment days?',
    answer:
      'The platform features an institutional Reliability Queue (Failed Work Queue) monitored by the TPO team. Any background task, such as schedule notifications or candidate round transitions that encounter network interruptions, is preserved with automated and manual retry controls.',
  },
];

export default function AboutPage({ brandLogo = null, themeToggle = null }) {
  const { user } = useAuth();
  const [activeRoleTab, setActiveRoleTab] = useState('all');
  const [openFaqIndex, setOpenFaqIndex] = useState(null);

  function toggleFaq(index) {
    setOpenFaqIndex((prev) => (prev === index ? null : index));
  }

  const isStudent = user?.role === 'STUDENT';
  const isTpo = user?.role === 'TPO';

  return (
    <div className="about-layout" data-testid="about-page">
      {/* Stable Side Branding & Navigation Panel */}
      <aside className="about-sidebar" aria-label="PlacementDesk Platform Summary">
        <div className="about-sidebar__brand">
          {brandLogo || <BrandLogo variant="full" size="md" roleTag="Placement & Career Platform" />}
        </div>

        <nav className="about-sidebar__nav" aria-label="Page navigation">
          <div className="about-sidebar__nav-header">
            <Compass size={14} aria-hidden="true" />
            <span>Guide Navigation</span>
          </div>
          <a href="#roles" className="about-sidebar__nav-link">Platform Portals</a>
          <a href="#workflow" className="about-sidebar__nav-link">Recruitment Funnel</a>
          <a href="#architecture" className="about-sidebar__nav-link">System Integrity</a>
          <a href="#faq" className="about-sidebar__nav-link">Frequently Asked Questions</a>
        </nav>

        <div className="about-sidebar__actions">
          {isStudent && (
            <Link to="/dashboard" className="about-sidebar-btn">
              Student Dashboard
            </Link>
          )}

          {isTpo && (
            <Link to="/tpo/dashboard" className="about-sidebar-btn">
              TPO Workspace
            </Link>
          )}

          {!user && (
            <>
              <Link to="/login" className="about-sidebar-btn">
                Sign In
              </Link>
              <Link to="/register" className="about-sidebar-btn">
                Register as Student
              </Link>
            </>
          )}
          {themeToggle}
        </div>
      </aside>

      {/* Main Independently Scrolling Content */}
      <main className="about-main-content">
        {/* 1. Introduction (Hero) */}
        <section className="about-hero">
          <h1 className="about-hero__title">How PlacementDesk Works</h1>
          <p className="about-hero__subtitle">
            PlacementDesk is a centralized campus placement platform that organizes and streamlines
            placement-related activities for students and the Training &amp; Placement Officer (TPO).
          </p>

          <div className="about-hero__cta-group">
            {isStudent && (
              <>
                <Link to="/dashboard" className="about-btn about-btn--primary">
                  <span>Go to Student Dashboard</span>
                  <ArrowRight size={16} />
                </Link>
                <Link to="/drives" className="about-btn about-btn--secondary">
                  <span>Browse Available Drives</span>
                </Link>
              </>
            )}

            {isTpo && (
              <>
                <Link to="/tpo/dashboard" className="about-btn about-btn--primary">
                  <span>Go to TPO Workspace</span>
                  <ArrowRight size={16} />
                </Link>
                <Link to="/tpo/drive-drafts" className="about-btn about-btn--secondary">
                  <span>Manage Recruitment Drives</span>
                </Link>
              </>
            )}

            {!user && (
              <>
                <Link to="/register" className="about-btn about-btn--primary">
                  <span>Register as Student</span>
                  <ArrowRight size={16} />
                </Link>
                <Link to="/login" className="about-btn about-btn--primary">
                  <span>Sign In to Your Account</span>
                </Link>
              </>
            )}
          </div>
        </section>

        {/* 2. Role-Based Features: Student & TPO Capabilities */}
        <section id="roles" className="about-section">
          <div className="about-section__header">
            <h2 className="about-section__title">Dedicated Workspaces for Students &amp; TPOs</h2>
            <p className="about-section__desc">
              Explore core operational workflows designed specifically for candidates and institutional administrators.
            </p>
          </div>

          {/* Role Filter Tabs */}
          <div className="about-role-tabs" role="tablist" aria-label="Role capabilities filter">
            <button
              type="button"
              role="tab"
              aria-selected={activeRoleTab === 'all'}
              className={`about-role-tab ${activeRoleTab === 'all' ? 'about-role-tab--active' : ''}`}
              onClick={() => setActiveRoleTab('all')}
            >
              All Roles
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={activeRoleTab === 'student'}
              className={`about-role-tab ${activeRoleTab === 'student' ? 'about-role-tab--active' : ''}`}
              onClick={() => setActiveRoleTab('student')}
            >
              Student Portal
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={activeRoleTab === 'tpo'}
              className={`about-role-tab ${activeRoleTab === 'tpo' ? 'about-role-tab--active' : ''}`}
              onClick={() => setActiveRoleTab('tpo')}
            >
              TPO Workspace
            </button>
          </div>

          <div className="about-role-grid">
            {/* Student Role Card */}
            {(activeRoleTab === 'all' || activeRoleTab === 'student') && (
              <div className="about-role-card">
                <div className="about-role-card__header">
                  <div className="about-role-card__icon-badge">
                    <GraduationCap size={24} />
                  </div>
                  <div>
                    <h3 className="about-role-card__title">For Students</h3>
                    <span className="about-role-card__subtitle">Candidate Portal &amp; Career Tracking</span>
                  </div>
                </div>

                <ul className="about-feature-list">
                  {STUDENT_CAPABILITIES.map((cap) => (
                    <li key={cap.title} className="about-feature-item">
                      <Check size={16} className="about-feature-check" />
                      <div>
                        <strong>{cap.title}:</strong> {cap.desc}
                      </div>
                    </li>
                  ))}
                </ul>

                <div className="about-role-card__footer">
                  <Link to={isStudent ? '/profile' : '/register'} className="about-card-link">
                    <span>{isStudent ? 'Go to Profile' : 'Register as a Candidate'}</span>
                    <ArrowRight size={14} />
                  </Link>
                </div>
              </div>
            )}

            {/* TPO Role Card */}
            {(activeRoleTab === 'all' || activeRoleTab === 'tpo') && (
              <div className="about-role-card">
                <div className="about-role-card__header">
                  <div className="about-role-card__icon-badge">
                    <BriefcaseBusiness size={24} />
                  </div>
                  <div>
                    <h3 className="about-role-card__title">For Placement Officers (TPO)</h3>
                    <span className="about-role-card__subtitle">Administrative Mission Control</span>
                  </div>
                </div>

                <ul className="about-feature-list">
                  {TPO_CAPABILITIES.map((cap) => (
                    <li key={cap.title} className="about-feature-item">
                      <Check size={16} className="about-feature-check" />
                      <div>
                        <strong>{cap.title}:</strong> {cap.desc}
                      </div>
                    </li>
                  ))}
                </ul>

                <div className="about-role-card__footer">
                  <Link to={isTpo ? '/tpo/dashboard' : '/login'} className="about-card-link">
                    <span>{isTpo ? 'Open TPO Dashboard' : 'Sign In as Officer'}</span>
                    <ArrowRight size={14} />
                  </Link>
                </div>
              </div>
            )}
          </div>
        </section>

        {/* 3. End-to-End Placement Journey */}
        <section id="workflow" className="about-section">
          <div className="about-section__header">
            <h2 className="about-section__title">The Complete Campus Placement Journey</h2>
            <p className="about-section__desc">
              A structured 6-stage recruitment sequence matching the verified platform lifecycle.
            </p>
          </div>

          <div className="about-pipeline-grid">
            {WORKFLOW_STEPS.map((step) => {
              const Icon = step.icon;
              return (
                <div key={step.number} className="about-pipeline-card">
                  <div className="about-pipeline-card__top">
                    <span className="about-pipeline-card__num">{step.number}</span>
                    <span className="about-pipeline-card__badge">{step.badge}</span>
                  </div>
                  <div className="about-pipeline-card__icon-wrap">
                    <Icon size={20} className="about-pipeline-card__icon" />
                  </div>
                  <h3 className="about-pipeline-card__title">{step.title}</h3>
                  <p className="about-pipeline-card__text">{step.desc}</p>
                </div>
              );
            })}
          </div>
        </section>

        {/* 4. Platform Architecture & Integrity */}
        <section id="architecture" className="about-section">
          <div className="about-section__header">
            <h2 className="about-section__title">Engineered for Accuracy &amp; Compliance</h2>
            <p className="about-section__desc">
              Campus recruitment involves high stakes for institutions and students. PlacementDesk is built
              with strict verification barriers, deterministic rules, and operational resilience.
            </p>
          </div>

          <div className="about-pillars-grid">
            {PLATFORM_PILLARS.map((pillar) => {
              const Icon = pillar.icon;
              return (
                <div key={pillar.title} className="about-pillar-card">
                  <div className="about-pillar-card__icon">
                    <Icon size={22} />
                  </div>
                  <h3 className="about-pillar-card__title">{pillar.title}</h3>
                  <p className="about-pillar-card__text">{pillar.desc}</p>
                </div>
              );
            })}
          </div>
        </section>

        {/* 5. Frequently Asked Questions (FAQ) */}
        <section id="faq" className="about-section">
          <div className="about-section__header">
            <h2 className="about-section__title">Frequently Asked Questions</h2>
            <p className="about-section__desc">
              Direct answers to common institutional inquiries regarding account verification, application cutoffs, resume limits, and interview coordination.
            </p>
          </div>

          <div className="about-faq-list" role="region" aria-label="Frequently Asked Questions">
            {FAQS.map((faq, idx) => {
              const isOpen = openFaqIndex === idx;
              return (
                <div
                  key={faq.question}
                  className={`about-faq-item ${isOpen ? 'about-faq-item--open' : ''}`}
                >
                  <button
                    type="button"
                    className="about-faq-question"
                    id={`faq-question-${idx}`}
                    onClick={() => toggleFaq(idx)}
                    aria-expanded={isOpen}
                    aria-controls={`faq-answer-${idx}`}
                  >
                    <span className="about-faq-question-text">{faq.question}</span>
                    <span className="about-faq-icon" aria-hidden="true">
                      {isOpen ? <ChevronUp size={16} /> : <ChevronDown size={16} />}
                    </span>
                  </button>
                  {isOpen && (
                    <div
                      id={`faq-answer-${idx}`}
                      className="about-faq-answer"
                      role="region"
                      aria-labelledby={`faq-question-${idx}`}
                    >
                      <p>{faq.answer}</p>
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        </section>

        {/* 7. Bottom Call to Action */}
        <section className="about-cta-card">
          <div className="about-cta-card__content">
            <h2 className="about-cta-card__title">Ready to Begin?</h2>
            <p className="about-cta-card__text">
              Log in to access your placement dashboard or register your student account to participate
              in upcoming campus recruitment drives.
            </p>
          </div>
          <div className="about-cta-card__actions">
            {isStudent && (
              <Link to="/dashboard" className="about-btn about-btn--primary">
                <span>View Dashboard</span>
                <ArrowRight size={16} />
              </Link>
            )}

            {isTpo && (
              <Link to="/tpo/dashboard" className="about-btn about-btn--primary">
                <span>TPO Operations</span>
                <ArrowRight size={16} />
              </Link>
            )}

            {!user && (
              <>
                <Link to="/register" className="about-btn about-btn--primary">
                  <span>Register as Student</span>
                  <ArrowRight size={16} />
                </Link>
                <Link to="/login" className="about-btn about-btn--primary">
                  <span>Sign In</span>
                </Link>
              </>
            )}
          </div>
        </section>
      </main>
    </div>
  );
}
