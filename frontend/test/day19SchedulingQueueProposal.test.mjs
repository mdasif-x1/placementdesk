import { describe, it, before, after } from 'node:test';
import assert from 'node:assert/strict';
import React from 'react';
import { renderToString } from 'react-dom/server';
import { transformWithOxc } from 'vite';
import fs from 'node:fs';
import path from 'node:path';

describe('Day 19 Manual Allocation & Deterministic Proposal UI (T37 & T38)', () => {
  let TpoSchedulingPage;
  const tempDir = path.resolve('test/.test-cache-day19');

  before(async () => {
    if (!fs.existsSync(tempDir)) {
      fs.mkdirSync(tempDir, { recursive: true });
    }

    const mockAuthApiPath = path.join(tempDir, 'mockAuthApi.mjs');
    fs.writeFileSync(mockAuthApiPath, `
      export const fetchRooms = async () => [
        { id: 1, name: 'Room 101', building: 'Academic Block', capacity: 2, isActive: true }
      ];
      export const createRoom = async () => ({});
      export const updateRoom = async () => ({});
      export const toggleRoomStatus = async () => ({});
      export const fetchPanels = async () => [
        { id: 1, name: 'Panel Alpha', isActive: true, members: [{ id: 1, name: 'Dr. Smith', email: 'smith@univ.edu', isActive: true }] }
      ];
      export const createPanel = async () => ({});
      export const updatePanel = async () => ({});
      export const togglePanelStatus = async () => ({});
      export const addPanelMember = async () => ({});
      export const updatePanelMember = async () => ({});
      export const togglePanelMemberStatus = async () => ({});
      export const addAvailabilitySlot = async () => ({});
      export const fetchMemberAvailabilitySlots = async () => [];
      export const toggleAvailabilitySlotStatus = async () => ({});
      export const fetchTpoDriveDrafts = async () => [
        { id: 1, title: 'Google Campus Drive', companyName: 'Google', status: 'IN_PROGRESS' }
      ];
      export const fetchDriveRounds = async () => [
        { id: 1, roundSequence: 1, name: 'Technical Interview', roundType: 'INTERVIEW' }
      ];
      export const fetchRoundParticipants = async () => [];
      export const fetchRoundAllocations = async () => [];
      export const fetchDriveAllocations = async () => [];
      export const createAllocation = async () => ({});
      export const checkAllocationConflict = async () => ({ hasConflict: false, details: [] });
      export const updateAllocation = async () => ({});
      export const cancelAllocation = async () => ({});
      export const fetchScheduleQueue = async () => [
        { studentId: 101, fullName: 'Student One', rollNumber: 'CS-001', branch: 'CSE', email: 's1@test.edu', isAllocated: false, allocationStatus: 'UNSCHEDULED' }
      ];
      export const generateScheduleProposal = async () => ({
        proposedCount: 1,
        unallocatedCount: 0,
        proposedAllocations: [],
        unallocatedStudents: []
      });
      export const fetchRoundProposals = async () => [];
      export const acceptProposal = async () => ({});
      export const rejectProposal = async () => ({});
      export const acceptAllProposals = async () => ({ acceptedCount: 0 });
      export const clearProposals = async () => ({});
      export const fetchStudentPublishedSchedules = async () => [];
    `, 'utf8');

    const pagePath = path.resolve('src/routes/TpoSchedulingPage.jsx');
    let pageSrc = fs.readFileSync(pagePath, 'utf8');
    pageSrc = pageSrc.replace("import './TpoSchedulingPage.css';", '// css import omitted for node test');
    pageSrc = pageSrc.replace("from '../api/authApi';", "from './mockAuthApi.mjs';");
    pageSrc = pageSrc.replace(
      "import { useSearchParams, Link } from 'react-router-dom';",
      "import React from 'react'; const useSearchParams = () => [new URLSearchParams('tab=allocations&driveId=1&roundId=1'), () => {}]; const Link = ({children, ...props}) => React.createElement('a', props, children);"
    );

    const transformed = await transformWithOxc(pageSrc, 'TpoSchedulingPage.jsx');
    const compiledPath = path.join(tempDir, 'TpoSchedulingPage.mjs');
    fs.writeFileSync(compiledPath, transformed.code, 'utf8');

    const mod = await import('file:///' + compiledPath.replace(/\\/g, '/'));
    TpoSchedulingPage = mod.default;
  });

  after(() => {
    try {
      if (fs.existsSync(tempDir)) {
        fs.rmSync(tempDir, { recursive: true, force: true });
      }
    } catch {
      // Ignore cleanup error
    }
  });

  it('T37 & T38: Renders Candidate Scheduling Queue and Proposal Generation action', () => {
    const html = renderToString(React.createElement(TpoSchedulingPage));
    assert.ok(html.includes('Candidate Scheduling Queue'), 'Must display candidate scheduling queue heading');
    assert.ok(html.includes('Generate Proposal'), 'Must render Generate Proposal button');
    assert.ok(html.includes('+ Schedule Interview'), 'Must render manual Schedule Interview button');
  });

  it('T37 Privacy: Confirmed allocations are tagged as Draft Version 1 (Unpublished)', () => {
    const html = renderToString(React.createElement(TpoSchedulingPage));
    assert.ok(html.includes('Draft Version 1 (Unpublished)'), 'Must display draft unpublished badge in allocations view');
  });

  it('T37 Navigation: Tab list includes Panels, Rooms, Availability, and Interview Allocations', () => {
    const html = renderToString(React.createElement(TpoSchedulingPage));
    assert.ok(html.includes('Interview Panels'), 'Must contain panels tab');
    assert.ok(html.includes('Rooms &amp; Locations'), 'Must contain rooms tab');
    assert.ok(html.includes('Availability Slots'), 'Must contain availability tab');
    assert.ok(html.includes('Interview Allocations'), 'Must contain allocations tab');
  });
});
