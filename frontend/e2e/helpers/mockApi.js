/**
 * Deterministic API Mock Engine for Playwright Browser Acceptance Journeys
 * Simulates PlacementDesk backend API endpoints in-browser via page.route().
 */

export function createMockState() {
  return {
    currentUser: null,
    registeredStudents: [
      {
        id: 201,
        fullName: 'Aarav Sharma',
        email: 'aarav.sharma@college.edu',
        rollNumber: 'CS-2024-042',
        branch: 'Computer Science and Engineering',
        batch: '2024',
        state: 'PENDING_APPROVAL',
        accountState: 'PENDING_APPROVAL',
        registeredAt: new Date().toISOString(),
      },
    ],
    studentProfile: {
      id: 201,
      fullName: 'Aarav Sharma',
      rollNumber: 'CS-2024-042',
      branch: 'Computer Science and Engineering',
      batch: '2024',
      phoneNumber: '9876543210',
      skills: ['React', 'Java', 'Spring Boot', 'MySQL'],
      githubUrl: 'https://github.com/aaravsharma',
      linkedinUrl: 'https://linkedin.com/in/aaravsharma',
      portfolioUrl: '',
      projects: [],
      internships: [],
      certifications: [],
      completenessPercentage: 85,
      completenessChecklist: [
        { key: 'personal', label: 'Personal Information', complete: true, required: true },
        { key: 'skills', label: 'Technical Skills', complete: true, required: true },
      ],
      isSubmitted: false,
    },
    academicRecord: {
      id: 301,
      studentId: 201,
      tenthPercentage: 88.5,
      twelfthPercentage: 86.0,
      diplomaPercentage: null,
      cgpa: 8.75,
      activeBacklogs: 0,
      historyOfBacklogs: 0,
      status: 'SUBMITTED',
      verificationStatus: 'SUBMITTED',
      verifierNotes: '',
    },
    resumes: [
      {
        id: 401,
        fileName: 'Aarav_Sharma_SDE_Resume.pdf',
        originalFileName: 'Aarav_Sharma_SDE_Resume.pdf',
        fileUrl: '/resumes/aarav.pdf',
        versionNumber: 1,
        active: true,
        isPrimary: true,
        sizeBytes: 1048576,
        uploadedAt: new Date().toISOString(),
      },
    ],
    companies: [
      { id: 10, name: 'Microsoft' },
      { id: 11, name: 'Google' },
    ],
    drives: [
      {
        id: 501,
        title: 'Google Cloud Software Engineer 2026',
        companyName: 'Google',
        jobDescription: 'Design and develop highly scalable cloud microservices.',
        minCgpa: 7.5,
        allowedBranches: ['Computer Science and Engineering', 'Information Technology'],
        maxBacklogs: 0,
        status: 'PUBLISHED',
        publishedAt: new Date().toISOString(),
        totalVacancies: 10,
        rounds: [
          { id: 601, roundSequence: 1, name: 'Online Technical Assessment', roundType: 'ONLINE_TEST', resultsPublished: true },
          { id: 602, roundSequence: 2, name: 'Technical Interview', roundType: 'INTERVIEW', resultsPublished: true },
          { id: 603, roundSequence: 3, name: 'Bar Raiser & HR Round', roundType: 'HR', resultsPublished: false },
        ],
      },
      {
        id: 502,
        title: 'Microsoft Azure Systems Engineer',
        companyName: 'Microsoft',
        jobDescription: 'Build next-gen cloud systems and platform reliability tools.',
        minCgpa: 8.0,
        allowedBranches: ['Computer Science and Engineering'],
        maxBacklogs: 0,
        status: 'DRAFT',
        rounds: [
          { id: 611, roundSequence: 1, name: 'Coding Assessment', roundType: 'ONLINE_TEST', resultsPublished: false },
        ],
      },
    ],
    applications: [],
    roundParticipants: {
      601: [
        {
          id: 701,
          studentId: 201,
          studentName: 'Aarav Sharma',
          fullName: 'Aarav Sharma',
          studentEmail: 'aarav.sharma@college.edu',
          rollNumber: 'CS-2024-042',
          branch: 'Computer Science and Engineering',
          cgpa: 8.9,
          qualificationStatus: 'QUALIFIED',
          score: 94,
          remarks: 'Qualified in Round 1 Online Test.',
        },
      ],
      602: [
        {
          id: 702,
          studentId: 201,
          studentName: 'Aarav Sharma',
          fullName: 'Aarav Sharma',
          studentEmail: 'aarav.sharma@college.edu',
          rollNumber: 'CS-2024-042',
          branch: 'Computer Science and Engineering',
          cgpa: 8.9,
          qualificationStatus: 'QUALIFIED',
          score: 90,
          remarks: 'Cleared technical interview with strong problem solving.',
        },
      ],
      603: [
        {
          id: 703,
          studentId: 201,
          studentName: 'Aarav Sharma',
          fullName: 'Aarav Sharma',
          studentEmail: 'aarav.sharma@college.edu',
          rollNumber: 'CS-2024-042',
          branch: 'Computer Science and Engineering',
          cgpa: 8.9,
          qualificationStatus: 'PENDING',
          score: null,
          remarks: '',
        },
      ],
    },
    rooms: [
      { id: 801, name: 'Tech Interview Suite A', building: 'Innovation Hub', capacity: 2, isActive: true },
      { id: 802, name: 'Tech Interview Suite B', building: 'Innovation Hub', capacity: 2, isActive: true },
    ],
    panels: [
      {
        id: 901,
        name: 'Cloud Core Panel 1',
        isActive: true,
        members: [{ id: 951, name: 'Dr. Jane Smith', email: 'jane.smith@univ.edu', isActive: true }],
      },
    ],
    allocations: [
      {
        id: 1001,
        driveId: 501,
        roundId: 601,
        studentId: 201,
        studentName: 'Aarav Sharma',
        studentEmail: 'aarav.sharma@college.edu',
        candidateName: 'Aarav Sharma',
        rollNumber: 'CS-2024-042',
        studentRollNumber: 'CS-2024-042',
        studentBranch: 'Computer Science and Engineering',
        roomId: 801,
        roomName: 'Tech Interview Suite A',
        panelId: 901,
        panelName: 'Cloud Core Panel 1',
        startTime: '2026-11-15T10:00:00',
        endTime: '2026-11-15T10:45:00',
        status: 'CONFIRMED',
        isPublished: true,
        version: 1,
      },
    ],
    placementDaySessions: [
      {
        id: 1101,
        sessionId: 'SESS-501-601-01',
        driveId: 501,
        driveTitle: 'Google Cloud Software Engineer 2026',
        roundId: 601,
        roundName: 'Online Technical Assessment',
        roundSequence: 1,
        studentId: 201,
        studentName: 'Aarav Sharma',
        candidateName: 'Aarav Sharma',
        rollNumber: 'CS-2024-042',
        studentRollNumber: 'CS-2024-042',
        studentBranch: 'Computer Science and Engineering',
        roomId: 801,
        roomName: 'Tech Interview Suite A',
        panelName: 'Cloud Core Panel 1',
        scheduledStartTime: '2026-11-15T10:00:00',
        scheduledEndTime: '2026-11-15T10:45:00',
        actualStartTime: '2026-11-15T10:05:00',
        actualEndTime: '2026-11-15T10:48:00',
        sessionStatus: 'COMPLETED',
        state: 'COMPLETED',
        candidateStatus: 'CLEARED',
        outcome: 'QUALIFIED',
        timeSlot: '10:00 AM - 10:45 AM',
        notes: 'Exceptional system design and problem solving demonstrated.',
      },
    ],
    eligibleOfferCandidates: [
      {
        studentId: 201,
        studentName: 'Aarav Sharma',
        fullName: 'Aarav Sharma',
        email: 'aarav.sharma@college.edu',
        rollNumber: 'CS-2024-042',
        branch: 'Computer Science and Engineering',
        finalRoundCleared: 'Technical Interview (Round 2)',
        finalRoundName: 'Technical Interview',
        offerStatus: null,
        hasActiveOffer: false,
        currentVersion: null,
      },
    ],
    offers: [],
  };
}

export async function setupApiMock(page, state) {
  // Catch all /api/ network calls and fulfill with deterministic responses
  await page.route('**/api/**', async (route) => {
    const request = route.request();
    const url = new URL(request.url());
    const pathname = url.pathname;
    const method = request.method();

    // Do not intercept frontend source files like /src/api/authApi.js
    if (pathname.startsWith('/src/') || pathname.endsWith('.js') || pathname.endsWith('.jsx')) {
      return route.fallback();
    }

    // 1. Auth & Session
    if (pathname === '/api/auth/me') {
      if (!state.currentUser) {
        return route.fulfill({ status: 401, json: { message: 'Unauthorized' } });
      }
      return route.fulfill({ status: 200, json: state.currentUser });
    }

    if (pathname === '/api/auth/login' && method === 'POST') {
      const body = request.postDataJSON() || {};
      const { email } = body;

      if (email.includes('tpo') || email === 'tpo@college.edu') {
        state.currentUser = {
          id: 1,
          fullName: 'Campus TPO Officer',
          email: 'tpo@college.edu',
          role: 'TPO',
        };
        return route.fulfill({ status: 200, json: state.currentUser });
      }

      state.currentUser = {
        id: 201,
        fullName: 'Aarav Sharma',
        email: email || 'aarav.sharma@college.edu',
        role: 'STUDENT',
      };
      return route.fulfill({ status: 200, json: state.currentUser });
    }

    if (pathname === '/api/auth/register' && method === 'POST') {
      const body = request.postDataJSON() || {};
      const newStudent = {
        id: state.registeredStudents.length + 201,
        fullName: body.fullName || 'Registered Student',
        email: body.email,
        rollNumber: body.rollNumber || 'CS-2024-NEW',
        branch: body.branch || 'Computer Science and Engineering',
        batch: body.batch || '2024',
        state: 'PENDING_APPROVAL',
        accountState: 'PENDING_APPROVAL',
        registeredAt: new Date().toISOString(),
      };
      state.registeredStudents.push(newStudent);
      return route.fulfill({
        status: 201,
        json: {
          message: 'Account created successfully! Your registration is pending TPO verification.',
          studentId: newStudent.id,
        },
      });
    }

    if (pathname === '/api/auth/logout') {
      state.currentUser = null;
      return route.fulfill({ status: 200, json: { message: 'Logged out successfully' } });
    }

    // 2. TPO Student Admin
    if (pathname === '/api/admin/students' && method === 'GET') {
      return route.fulfill({
        status: 200,
        json: {
          content: state.registeredStudents,
          totalPages: 1,
          totalElements: state.registeredStudents.length,
          page: 0,
          size: 20,
        },
      });
    }

    if (pathname.match(/^\/api\/admin\/students\/\d+\/(state|approve)$/) && (method === 'PUT' || method === 'POST')) {
      const parts = pathname.split('/');
      const studentId = parseInt(parts[4], 10);
      const body = request.postDataJSON() || {};
      const student = state.registeredStudents.find((s) => s.id === studentId);
      if (student) {
        student.state = body.state || 'APPROVED';
        student.accountState = 'APPROVED';
      }
      return route.fulfill({ status: 200, json: student || { state: 'APPROVED', accountState: 'APPROVED' } });
    }

    // 3. Student Profile & Academics
    if (pathname === '/api/student/profile' && method === 'GET') {
      return route.fulfill({ status: 200, json: state.studentProfile });
    }

    if (pathname === '/api/student/profile/draft' && method === 'PUT') {
      const body = request.postDataJSON() || {};
      state.studentProfile = { ...state.studentProfile, ...body, isSubmitted: false };
      return route.fulfill({ status: 200, json: state.studentProfile });
    }

    if (pathname === '/api/student/profile/submit' && method === 'POST') {
      state.studentProfile.isSubmitted = true;
      return route.fulfill({ status: 200, json: state.studentProfile });
    }

    if (pathname === '/api/student/academics' && method === 'GET') {
      return route.fulfill({ status: 200, json: state.academicRecord });
    }

    if (pathname === '/api/student/academics' && method === 'POST') {
      const body = request.postDataJSON() || {};
      state.academicRecord = {
        ...state.academicRecord,
        ...body,
        verificationStatus: 'SUBMITTED',
      };
      return route.fulfill({ status: 200, json: state.academicRecord });
    }

    if (pathname.match(/^\/api\/admin\/academics(\/pending)?$/) && method === 'GET') {
      return route.fulfill({
        status: 200,
        json: {
          content: [
            {
              recordId: state.academicRecord.id,
              id: state.academicRecord.id,
              studentId: 201,
              studentName: 'Aarav Sharma',
              studentEmail: 'aarav.sharma@college.edu',
              rollNumber: 'CS-2024-042',
              branch: 'Computer Science and Engineering',
              batch: '2024',
              submissionVersion: 1,
              tenthPercentage: state.academicRecord.tenthPercentage,
              twelfthPercentage: state.academicRecord.twelfthPercentage,
              cgpa: state.academicRecord.cgpa,
              activeBacklogs: state.academicRecord.activeBacklogs,
              historyOfBacklogs: state.academicRecord.historyOfBacklogs,
              verificationStatus: state.academicRecord.verificationStatus,
            },
          ],
          totalPages: 1,
          totalElements: 1,
          number: 0,
        },
      });
    }

    if (pathname.match(/^\/api\/admin\/academics\/\d+\/(verify|approve)$/) && (method === 'PUT' || method === 'POST')) {
      state.academicRecord.status = 'VERIFIED';
      state.academicRecord.verificationStatus = 'VERIFIED';
      return route.fulfill({ status: 200, json: state.academicRecord });
    }

    // 4. Student Resumes
    if (pathname === '/api/student/resumes' && method === 'GET') {
      return route.fulfill({
        status: 200,
        json: {
          content: state.resumes,
          totalPages: 1,
          totalElements: state.resumes.length,
          number: 0,
        },
      });
    }

    if (pathname === '/api/student/resumes' && method === 'POST') {
      const newResume = {
        id: state.resumes.length + 401,
        fileName: 'Aarav_Sharma_Active_Resume.pdf',
        fileUrl: '/resumes/active.pdf',
        isPrimary: true,
        uploadedAt: new Date().toISOString(),
      };
      state.resumes.push(newResume);
      return route.fulfill({ status: 201, json: newResume });
    }

    // 5. Drives & Applications
    if (pathname === '/api/student/drives' && method === 'GET') {
      const published = state.drives.filter((d) => d.status === 'PUBLISHED');
      const list = published.map((d) => ({
        ...d,
        driveId: d.id,
        isEligible: true,
        eligibilityReason: 'Meets minimum CGPA of ' + d.minCgpa,
        hasApplied: state.applications.some((app) => app.driveId === d.id),
      }));
      return route.fulfill({
        status: 200,
        json: {
          content: list,
          totalPages: 1,
          totalElements: list.length,
          page: 0,
          size: 10,
        },
      });
    }

    if (pathname.match(/^\/api\/student\/drives\/\d+\/eligibility$/) && method === 'GET') {
      return route.fulfill({
        status: 200,
        json: {
          eligible: true,
          reason: 'ELIGIBLE',
          missingCriteria: [],
        },
      });
    }

    if (pathname.match(/^\/api\/student\/drives\/\d+\/(applications|apply)$/) && method === 'POST') {
      const driveId = parseInt(pathname.split('/')[4], 10);
      const app = {
        applicationId: 5001 + state.applications.length,
        driveId,
        studentId: 201,
        status: 'APPLIED',
        appliedAt: new Date().toISOString(),
      };
      state.applications.push(app);
      return route.fulfill({ status: 200, json: app });
    }

    if (pathname === '/api/student/applications' && method === 'GET') {
      return route.fulfill({ status: 200, json: state.applications });
    }

    // 6. TPO Companies & Drives
    if (pathname === '/api/tpo/companies' && method === 'GET') {
      return route.fulfill({
        status: 200,
        json: {
          content: state.companies,
          totalElements: state.companies.length,
          totalPages: 1,
        },
      });
    }

    if (pathname === '/api/tpo/drive-drafts' && method === 'GET') {
      return route.fulfill({
        status: 200,
        json: {
          content: state.drives,
          totalElements: state.drives.length,
          totalPages: 1,
        },
      });
    }

    if (pathname.match(/^\/api\/tpo\/drive-drafts\/\d+$/) && method === 'GET') {
      const driveId = parseInt(pathname.split('/')[4], 10);
      const drive = state.drives.find((d) => d.id === driveId) || state.drives[0];
      return route.fulfill({ status: 200, json: drive });
    }

    if (pathname === '/api/tpo/drives' && method === 'GET') {
      const published = state.drives.filter((d) => d.status !== 'DRAFT');
      return route.fulfill({
        status: 200,
        json: {
          content: published,
          totalElements: published.length,
          totalPages: 1,
        },
      });
    }

    if (pathname === '/api/tpo/drive-drafts' && method === 'POST') {
      const body = request.postDataJSON() || {};
      const newDrive = {
        id: 500 + state.drives.length + 1,
        title: body.title || 'New Campus Drive',
        companyName: body.companyName || 'Campus Partner',
        jobDescription: body.jobDescription || 'Software Engineering Role',
        minCgpa: body.minCgpa || 7.0,
        allowedBranches: body.allowedBranches || ['Computer Science and Engineering'],
        maxBacklogs: body.maxBacklogs || 0,
        status: 'DRAFT',
        rounds: [],
      };
      state.drives.push(newDrive);
      return route.fulfill({ status: 201, json: newDrive });
    }

    if (pathname.match(/^\/api\/tpo\/(drive-drafts|drives)\/\d+\/publish$/) && method === 'POST') {
      const parts = pathname.split('/');
      const driveId = parseInt(parts[parts.length - 2], 10);
      const drive = state.drives.find((d) => d.id === driveId);
      if (drive) {
        drive.status = 'PUBLISHED';
        drive.publishedAt = new Date().toISOString();
      }
      return route.fulfill({ status: 200, json: drive || { status: 'PUBLISHED' } });
    }

    // 7. Rounds & Results
    if (pathname.match(/^\/api\/tpo\/drives\/\d+\/rounds$/) && method === 'GET') {
      const driveId = parseInt(pathname.split('/')[4], 10);
      const drive = state.drives.find((d) => d.id === driveId);
      return route.fulfill({ status: 200, json: drive ? drive.rounds : [] });
    }

    if (pathname.match(/^\/api\/tpo\/drives\/\d+\/review-queue$/) && method === 'GET') {
      return route.fulfill({ status: 200, json: [] });
    }

    if (pathname.match(/^\/api\/tpo\/(?:drives\/\d+\/)?rounds\/(\d+)\/participants$/) && method === 'GET') {
      const match = pathname.match(/\/rounds\/(\d+)\/participants$/);
      const roundId = match ? parseInt(match[1], 10) : 601;
      const list = state.roundParticipants[roundId] || state.roundParticipants[601] || [];
      return route.fulfill({ status: 200, json: list });
    }

    if (pathname.match(/^\/api\/tpo\/(?:drives\/\d+\/)?rounds\/\d+\/publish$/) && method === 'POST') {
      const roundId = parseInt(pathname.split('/')[4], 10) || 601;
      return route.fulfill({
        status: 200,
        json: {
          roundId,
          resultsPublished: true,
          publishedAt: new Date().toISOString(),
          totalEvaluated: 1,
          qualifiedCount: 1,
        },
      });
    }

    // 8. Scheduling
    if (pathname === '/api/tpo/scheduling/rooms' && method === 'GET') {
      return route.fulfill({ status: 200, json: state.rooms });
    }

    if (pathname === '/api/tpo/scheduling/panels' && method === 'GET') {
      return route.fulfill({ status: 200, json: state.panels });
    }

    if (pathname.match(/^\/api\/tpo\/scheduling\/(?:rounds\/\d+\/)?queue$/) && method === 'GET') {
      return route.fulfill({
        status: 200,
        json: [
          {
            studentId: 201,
            fullName: 'Aarav Sharma',
            studentName: 'Aarav Sharma',
            rollNumber: 'CS-2024-042',
            branch: 'Computer Science and Engineering',
            isAllocated: true,
            allocationStatus: 'SCHEDULED',
          },
        ],
      });
    }

    if (pathname.match(/^\/api\/tpo\/scheduling\/(?:rounds\/\d+\/)?proposals$/) && method === 'GET') {
      return route.fulfill({ status: 200, json: [] });
    }

    if (pathname.match(/^\/api\/tpo\/scheduling\/(?:rounds\/\d+\/)?versions$/) && method === 'GET') {
      return route.fulfill({ status: 200, json: [] });
    }

    if (pathname.match(/^\/api\/tpo\/scheduling\/(?:rounds\/\d+\/|drives\/\d+\/)?allocations$/) && method === 'GET') {
      return route.fulfill({ status: 200, json: state.allocations });
    }

    if (pathname === '/api/tpo/scheduling/allocations' && method === 'POST') {
      const body = request.postDataJSON() || {};
      const alloc = {
        id: 1000 + state.allocations.length + 1,
        ...body,
        isPublished: true,
        version: 1,
      };
      state.allocations.push(alloc);
      return route.fulfill({ status: 201, json: alloc });
    }

    if (pathname === '/api/tpo/scheduling/publish' && method === 'POST') {
      return route.fulfill({
        status: 200,
        json: {
          version: 1,
          publishedAt: new Date().toISOString(),
          allocationCount: state.allocations.length,
        },
      });
    }

    // 9. Placement Day Operations Board
    if (pathname.match(/^\/api\/tpo\/placement-day\/rounds\/\d+\/board/) && method === 'GET') {
      return route.fulfill({
        status: 200,
        json: {
          roundId: 601,
          totalCount: 1,
          scheduledCount: 0,
          checkedInCount: 0,
          waitingCount: 0,
          inProgressCount: 0,
          completedCount: 1,
          absentCount: 0,
          sessions: state.placementDaySessions,
        },
      });
    }

    if (pathname.match(/^\/api\/tpo\/placement-day\/sessions/) && method === 'GET') {
      return route.fulfill({
        status: 200,
        json: {
          sessions: state.placementDaySessions,
          activeCount: 0,
          completedCount: 1,
          totalCount: 1,
        },
      });
    }

    // 10. Placement Offers
    if (pathname.match(/^\/api\/tpo\/offers\/(candidates|drives\/\d+\/selected-candidates)$/) && method === 'GET') {
      return route.fulfill({ status: 200, json: state.eligibleOfferCandidates });
    }

    if (pathname === '/api/tpo/offers' && method === 'GET') {
      return route.fulfill({ status: 200, json: state.offers });
    }

    if (pathname === '/api/tpo/offers' && method === 'POST') {
      const body = request.postDataJSON() || {};
      const newOffer = {
        id: 1200 + state.offers.length + 1,
        driveId: body.driveId || 501,
        driveTitle: 'Google Cloud Software Engineer 2026',
        studentId: body.studentId || 201,
        studentName: 'Aarav Sharma',
        candidateName: 'Aarav Sharma',
        rollNumber: 'CS-2024-042',
        studentRollNumber: 'CS-2024-042',
        roleDesignation: body.roleDesignation || body.jobRole || 'Associate Cloud Solutions Engineer',
        jobRole: body.roleDesignation || body.jobRole || 'Associate Cloud Solutions Engineer',
        compensationText: body.compensationText || '18,00,000 INR',
        ctcAmount: body.ctcAmount || 1800000,
        currency: 'INR',
        baseSalary: body.baseSalary || 1500000,
        status: 'ISSUED',
        version: 1,
        expiresAt: body.expiresAt || new Date(Date.now() + 7 * 86400000).toISOString(),
        issuedAt: new Date().toISOString(),
      };
      state.offers.push(newOffer);
      // Mark candidate as having an active offer
      const cand = state.eligibleOfferCandidates.find((c) => c.studentId === newOffer.studentId);
      if (cand) cand.hasActiveOffer = true;
      return route.fulfill({ status: 201, json: newOffer });
    }

    // 11. Dashboard Overviews
    if (pathname === '/api/student/dashboard/summary') {
      return route.fulfill({
        status: 200,
        json: {
          studentName: 'Aarav Sharma',
          rollNumber: 'CS-2024-042',
          academicStatus: state.academicRecord.verificationStatus,
          activeDrivesCount: state.drives.filter((d) => d.status === 'PUBLISHED').length,
          upcomingInterviewsCount: state.allocations.length,
          activeOffersCount: state.offers.length,
          pendingTasks: [],
        },
      });
    }

    if (pathname === '/api/tpo/dashboard/summary') {
      return route.fulfill({
        status: 200,
        json: {
          registrations: { pendingApprovalCount: state.registeredStudents.filter((s) => s.state === 'PENDING_APPROVAL').length, actionLabel: 'Review Students', targetUrl: '/admin/students' },
          academicReviews: { pendingVerificationCount: 0, actionLabel: 'Verify Academics', targetUrl: '/admin/academics' },
          drives: { activePublishedCount: 1, draftsCount: 1, actionLabel: 'Manage Drives', targetUrl: '/tpo/drive-drafts' },
          operations: { activeSessionsCount: 0, completedSessionsCount: 1, actionLabel: 'Placement Board', targetUrl: '/tpo/placement-day' },
          offers: { pendingDecisionCount: state.offers.length, actionLabel: 'Offers Management', targetUrl: '/tpo/offers' },
          reliability: { openIssuesCount: 0, actionLabel: 'System Clear', targetUrl: '/tpo/failed-work' },
        },
      });
    }

    // Fallback for unmatched API routes
    return route.fulfill({ status: 200, json: {} });
  });
}
