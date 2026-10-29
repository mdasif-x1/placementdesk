import { test, describe, before, after } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import React from 'react';
import { renderToString } from 'react-dom/server';
import { transformWithOxc } from 'vite';

describe('Day 18 Scheduling Resource Management Lifecycle Verification (T35)', () => {
  let TpoSchedulingPage;
  const tempDir = path.resolve('test/.test-cache-day18');

  before(async () => {
    if (!fs.existsSync(tempDir)) fs.mkdirSync(tempDir, { recursive: true });

    // Create a mock authApi module for Node test environment (since authApi.js references import.meta.env)
    const mockAuthApiPath = path.join(tempDir, 'mockAuthApi.mjs');
    fs.writeFileSync(mockAuthApiPath, `
      export const fetchRooms = async () => [];
      export const createRoom = async () => ({});
      export const updateRoom = async () => ({});
      export const toggleRoomStatus = async () => ({});
      export const fetchPanels = async () => [];
      export const createPanel = async () => ({});
      export const updatePanel = async () => ({});
      export const togglePanelStatus = async () => ({});
      export const addPanelMember = async () => ({});
      export const updatePanelMember = async () => ({});
      export const togglePanelMemberStatus = async () => ({});
      export const addAvailabilitySlot = async () => ({});
      export const fetchMemberAvailabilitySlots = async () => [];
      export const toggleAvailabilitySlotStatus = async () => ({});
      export const fetchTpoDriveDrafts = async () => [];
      export const fetchDriveRounds = async () => [];
      export const fetchRoundParticipants = async () => [];
      export const fetchRoundAllocations = async () => [];
      export const fetchDriveAllocations = async () => [];
      export const createAllocation = async () => ({});
      export const checkAllocationConflict = async () => ({ hasConflict: false, details: [] });
      export const updateAllocation = async () => ({});
      export const cancelAllocation = async () => ({});
      export const fetchScheduleQueue = async () => [];
      export const generateScheduleProposal = async () => ({ proposedCount: 0, unallocatedCount: 0, proposedAllocations: [], unallocatedStudents: [] });
      export const fetchRoundProposals = async () => [];
      export const acceptProposal = async () => ({});
      export const rejectProposal = async () => ({});
      export const acceptAllProposals = async () => ({ acceptedCount: 0 });
      export const clearProposals = async () => ({});
      export const fetchStudentPublishedSchedules = async () => [];
    `, 'utf8');

    // Read TpoSchedulingPage.jsx source, strip css import and redirect authApi import to mock
    const pagePath = path.resolve('src/routes/TpoSchedulingPage.jsx');
    let pageSrc = fs.readFileSync(pagePath, 'utf8');

    // Replace CSS import with empty comment for Node SSR test
    pageSrc = pageSrc.replace("import './TpoSchedulingPage.css';", '// css import omitted for node test');
    // Replace authApi import with mock
    pageSrc = pageSrc.replace("from '../api/authApi';", "from './mockAuthApi.mjs';");
    // Mock react-router-dom hooks and components for Node SSR
    pageSrc = pageSrc.replace(
      "import { useSearchParams, Link } from 'react-router-dom';",
      "import React from 'react'; const useSearchParams = () => [new URLSearchParams(), () => {}]; const Link = ({children, ...props}) => React.createElement('a', props, children);"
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

  test('TpoSchedulingPage renders main layout, header, tabs, and campus timezone note', () => {
    const html = renderToString(React.createElement(TpoSchedulingPage));
    
    // Header & title
    assert.ok(html.includes('Interview Scheduling Resources'), 'Should display header title');
    assert.ok(html.includes('Manage interview rooms, panel rosters, interviewer assignments, and calendar availability.'), 'Should display subtitle');

    // Campus-local timezone pill
    assert.ok(html.includes('Campus Local Time (IST / UTC+5:30)'), 'Should display campus-local calendar time indicator');

    // 4 Primary Resource Tabs
    assert.ok(html.includes('Interview Panels &amp; Interviewers') || html.includes('Interview Panels & Interviewers'), 'Should have Panels tab');
    assert.ok(html.includes('Rooms &amp; Locations') || html.includes('Rooms & Locations'), 'Should have Rooms tab');
    assert.ok(html.includes('Availability Slots'), 'Should have Availability tab');
    assert.ok(html.includes('Interview Allocations'), 'Should have Allocations tab (T36)');
  });

  test('TpoSchedulingPage initial state shows panels tab with create button and active toggle', () => {
    const html = renderToString(React.createElement(TpoSchedulingPage));
    assert.ok(html.includes('+ Create Interview Panel'), 'Panels tab should have + Create Interview Panel button');
    assert.ok(html.includes('Show active panels only'), 'Should include active-only toggle checkbox');
    assert.ok(html.includes('No interview panels configured'), 'Initial state with 0 panels shows empty state prompt');
  });

  test('TpoSchedulingPage includes semantic elements and accessible navigation', () => {
    const html = renderToString(React.createElement(TpoSchedulingPage));
    assert.ok(html.includes('aria-label="Scheduling resource tabs"'), 'Should contain accessible nav label');
    assert.ok(html.includes('tpo-scheduling-breadcrumb'), 'Should render breadcrumb navigation');
  });

  test('TpoSchedulingPage has Interview Allocations navigation capability', () => {
    const html = renderToString(React.createElement(TpoSchedulingPage));
    assert.ok(html.includes('Interview Allocations'), 'Should render Interview Allocations tab button');
  });
});
