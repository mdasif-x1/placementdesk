import { BrowserRouter, Routes, Route, useNavigate } from 'react-router-dom';
import { ThemeProvider } from './context/ThemeContext';
import { AuthProvider, useAuth } from './context/AuthContext';
import { UnsavedChangesProvider } from './context/UnsavedChangesContext';
import AppShell from './components/AppShell/AppShell';
import RegisterForm from './components/RegisterForm/RegisterForm';
import LoginForm from './components/LoginForm/LoginForm';
import ProtectedRoute from './components/ProtectedRoute/ProtectedRoute';
import Dashboard from './routes/Dashboard';
import StudentProfilePage from './routes/StudentProfilePage';
import TpoStudentAdminPage from './routes/TpoStudentAdminPage';
import ResetPasswordPage from './routes/ResetPasswordPage';
import './styles/tokens.css';
import TpoAcademicVerificationPage from './routes/TpoAcademicVerificationPage';
import StudentAcademicPage from './routes/StudentAcademicPage';
import StudentAcademicCorrectionPage from './routes/StudentAcademicCorrectionPage';
import TpoAcademicCorrectionPage from './routes/TpoAcademicCorrectionPage';
import StudentResumesPage from './routes/StudentResumesPage';
import TpoCompanyAdminPage from './routes/TpoCompanyAdminPage';
import TpoDriveDraftsPage from './routes/TpoDriveDraftsPage';
import StudentDrivesPage from './routes/StudentDrivesPage';
import StudentApplicationsPage from './routes/StudentApplicationsPage';
import TpoApplicantsPage from './routes/TpoApplicantsPage';
import TpoAnnouncementsPage from './routes/TpoAnnouncementsPage';
import TpoDriveRoundsPage from './routes/TpoDriveRoundsPage';
import TpoSchedulingPage from './routes/TpoSchedulingPage';
import StudentSchedulePage from './routes/StudentSchedulePage';
import TpoPlacementBoardPage from './routes/TpoPlacementBoardPage';
import TpoFailedWorkQueuePage from './routes/TpoFailedWorkQueuePage';
import StudentOffersPage from './routes/StudentOffersPage';
import TpoOffersPage from './routes/TpoOffersPage';
import TpoDashboardPage from './routes/TpoDashboardPage';
import AboutPage from './routes/AboutPage';
import ThemeSwitcher from './components/ThemeSwitcher/ThemeSwitcher';
import BrandLogo from './components/Brand/BrandLogo';

function LoginPage() {
  const navigate = useNavigate();
  const { login } = useAuth();

  function handleLoginSuccess(user) {
    login(user);

    if (user.role === 'TPO') {
      navigate('/tpo/dashboard');
      return;
    }

    navigate('/dashboard');
  }

  return (
    <LoginForm
      onLoginSuccess={handleLoginSuccess}
      themeToggle={<ThemeSwitcher className="login-form__theme-toggle" />}
    />
  );
}

function TpoDashboardRoute() {
  const { user } = useAuth();
  return <TpoDashboardPage currentUser={user} />;
}

function App() {
  return (
    <BrowserRouter>
      <ThemeProvider>
        <AuthProvider>
          <UnsavedChangesProvider>
            <AppShell>
            <Routes>
              <Route
                path="/register"
                element={
                  <RegisterForm
                    themeToggle={<ThemeSwitcher className="register-form__theme-toggle" />}
                  />
                }
              />

              <Route
                path="/reset-password"
                element={<ResetPasswordPage />}
              />

              <Route
                path="/about"
                element={
                  <AboutPage
                    brandLogo={<BrandLogo variant="full" size="md" roleTag="Placement & Career Platform" />}
                    themeToggle={<ThemeSwitcher className="about-sidebar__theme-toggle" />}
                  />
                }
              />

              <Route path="/login" element={<LoginPage />} />

              <Route
                path="/dashboard"
                element={
                  <ProtectedRoute allowedRole="STUDENT">
                    <Dashboard />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/profile"
                element={
                  <ProtectedRoute allowedRole="STUDENT">
                    <StudentProfilePage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/academics"
                element={
                  <ProtectedRoute allowedRole="STUDENT">
                    <StudentAcademicPage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/resumes"
                element={
                  <ProtectedRoute allowedRole="STUDENT">
                    <StudentResumesPage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/drives"
                element={
                  <ProtectedRoute allowedRole="STUDENT">
                    <StudentDrivesPage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/applications"
                element={
                  <ProtectedRoute allowedRole="STUDENT">
                    <StudentApplicationsPage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/schedules"
                element={
                  <ProtectedRoute allowedRole="STUDENT">
                    <StudentSchedulePage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/offers"
                element={
                  <ProtectedRoute allowedRole="STUDENT">
                    <StudentOffersPage />
                  </ProtectedRoute>
                }
              />


              <Route
                path="/academic-corrections"
                element={
                  <ProtectedRoute allowedRole="STUDENT">
                    <StudentAcademicCorrectionPage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/tpo/dashboard"
                element={
                  <ProtectedRoute allowedRole="TPO">
                    <TpoDashboardRoute />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/admin/students"
                element={
                  <ProtectedRoute allowedRole="TPO">
                    <TpoStudentAdminPage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/admin/academics"
                element={
                  <ProtectedRoute allowedRole="TPO">
                    <TpoAcademicVerificationPage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/admin/academic-corrections"
                element={
                  <ProtectedRoute allowedRole="TPO">
                    <TpoAcademicCorrectionPage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/tpo/companies"
                element={
                  <ProtectedRoute allowedRole="TPO">
                    <TpoCompanyAdminPage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/tpo/drive-drafts"
                element={
                  <ProtectedRoute allowedRole="TPO">
                    <TpoDriveDraftsPage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/tpo/drives/:driveId/applicants"
                element={
                  <ProtectedRoute allowedRole="TPO">
                    <TpoApplicantsPage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/tpo/announcements"
                element={
                  <ProtectedRoute allowedRole="TPO">
                    <TpoAnnouncementsPage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/tpo/drives/:driveId/rounds"
                element={
                  <ProtectedRoute allowedRole="TPO">
                    <TpoDriveRoundsPage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/tpo/scheduling"
                element={
                  <ProtectedRoute allowedRole="TPO">
                    <TpoSchedulingPage />
                  </ProtectedRoute>
                }
              />

                            <Route
                path="/tpo/placement-day"
                element={
                  <ProtectedRoute allowedRole="TPO">
                    <TpoPlacementBoardPage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/tpo/failed-work"
                element={
                  <ProtectedRoute allowedRole="TPO">
                    <TpoFailedWorkQueuePage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/tpo/offers"
                element={
                  <ProtectedRoute allowedRole="TPO">
                    <TpoOffersPage />
                  </ProtectedRoute>
                }
              />

              <Route path="/" element={<LoginPage />} />
            </Routes>
          </AppShell>
        </UnsavedChangesProvider>
      </AuthProvider>
    </ThemeProvider>
  </BrowserRouter>
  );
}

export default App;
