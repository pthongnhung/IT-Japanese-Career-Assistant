/**
 * Hằng số, bộ kiểm tra hợp lệ phía client và tiện ích xây dựng payload cho T006
 * (FR-PRO-002, AUX-006, API-012, BR-007, BR-030, BR-031, TC-023, TC-024).
 */

export const PROJECT_CATEGORIES = Object.freeze(['ACADEMIC', 'PERSONAL', 'TEAM']);
export const CERTIFICATION_STATUSES = Object.freeze(['ACHIEVED', 'AWAITING_RESULT', 'PLANNED']);

export const DEV_DEMO_PROFILE_SESSION_KEY = 'ijca.dev.demo.profile.v1';

const LOCAL_DATE_REGEX = /^(\d{4})-(0[1-9]|1[0-2])(?:-(0[1-9]|[12]\d|3[01]))?$/;

export function isValidHttpsUrl(raw) {
  if (typeof raw !== 'string') {
    return false;
  }
  const trimmed = raw.trim();
  if (!trimmed || trimmed.length > 500 || !trimmed.startsWith('https://')) {
    return false;
  }
  if (/[\s\u0000-\u001F]/.test(trimmed)) {
    return false;
  }
  try {
    const parsed = new URL(trimmed);
    return parsed.protocol === 'https:' && Boolean(parsed.hostname) && parsed.hostname.includes('.');
  } catch {
    return false;
  }
}

export function parseComparableDate(raw, endOfMonth = false) {
  if (typeof raw !== 'string') {
    return null;
  }
  const trimmed = raw.trim();
  if (!trimmed) {
    return null;
  }
  const match = LOCAL_DATE_REGEX.exec(trimmed);
  if (!match) {
    return null;
  }
  const year = Number(match[1]);
  const month = Number(match[2]);
  const day = match[3] ? Number(match[3]) : endOfMonth ? new Date(year, month, 0).getDate() : 1;
  const check = new Date(Date.UTC(year, month - 1, day));
  if (
    check.getUTCFullYear() !== year ||
    check.getUTCMonth() !== month - 1 ||
    check.getUTCDate() !== day
  ) {
    return null;
  }
  return `${String(year).padStart(4, '0')}-${String(month).padStart(2, '0')}-${String(day).padStart(2, '0')}`;
}

export function isValidLocalDate(raw) {
  if (!raw || !raw.trim()) {
    return true;
  }
  return parseComparableDate(raw, false) !== null;
}

export function isValidDateRange(startDate, endDate) {
  const hasStart = Boolean(startDate && startDate.trim());
  const hasEnd = Boolean(endDate && endDate.trim());
  const start = hasStart ? parseComparableDate(startDate, false) : null;
  const end = hasEnd ? parseComparableDate(endDate, true) : null;
  if (hasStart && !start) {
    return false;
  }
  if (hasEnd && !end) {
    return false;
  }
  if (start && end) {
    return end >= start;
  }
  return true;
}

export function generateClientUuid() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0;
    const v = c === 'x' ? r : (r & 0x3) | 0x8;
    return v.toString(16);
  });
}

export function validateProjectDraft(draft) {
  const errors = {};
  const name = (draft?.name || '').trim();
  const contribution = (draft?.contribution || '').trim();
  const teamSize = Number(draft?.teamSize);
  const evidenceUrl = (draft?.evidenceUrl || '').trim();
  const startDate = (draft?.startDate || '').trim();
  const endDate = (draft?.endDate || '').trim();

  if (!name) {
    errors.name = 'REQUIRED';
  } else if (name.length > 200) {
    errors.name = 'TOO_LONG';
  }

  if (!PROJECT_CATEGORIES.includes(draft?.projectCategory)) {
    errors.projectCategory = 'REQUIRED';
  }

  if (!Number.isInteger(teamSize) || teamSize < 1 || teamSize > 500) {
    errors.teamSize = 'INVALID';
  }

  if (!contribution) {
    errors.contribution = 'REQUIRED';
  } else if (contribution.length > 2000) {
    errors.contribution = 'TOO_LONG';
  }

  if (evidenceUrl && !isValidHttpsUrl(evidenceUrl)) {
    errors.evidenceUrl = 'INVALID_HTTPS';
  }

  if (startDate && !isValidLocalDate(startDate)) {
    errors.startDate = 'INVALID_DATE';
  }
  if (endDate && !isValidLocalDate(endDate)) {
    errors.endDate = 'INVALID_DATE';
  } else if (!isValidDateRange(startDate, endDate)) {
    errors.endDate = 'BEFORE_START';
  }

  return { isValid: Object.keys(errors).length === 0, errors };
}

export function validateCertificationDraft(draft) {
  const errors = {};
  const name = (draft?.name || '').trim();
  const date = (draft?.date || '').trim();
  const evidenceUrl = (draft?.evidenceUrl || '').trim();

  if (!name) {
    errors.name = 'REQUIRED';
  } else if (name.length > 200) {
    errors.name = 'TOO_LONG';
  }

  if (!CERTIFICATION_STATUSES.includes(draft?.status)) {
    errors.status = 'REQUIRED';
  }

  if (date && !isValidLocalDate(date)) {
    errors.date = 'INVALID_DATE';
  }

  if (evidenceUrl && !isValidHttpsUrl(evidenceUrl)) {
    errors.evidenceUrl = 'INVALID_HTTPS';
  }

  return { isValid: Object.keys(errors).length === 0, errors };
}

export function validateWorkExperienceDraft(draft) {
  const errors = {};
  const company = (draft?.company || '').trim();
  const role = (draft?.role || '').trim();
  const startDate = (draft?.startDate || '').trim();
  const endDate = (draft?.endDate || '').trim();
  const evidenceUrl = (draft?.evidenceUrl || '').trim();

  if (!company) {
    errors.company = 'REQUIRED';
  }
  if (!role) {
    errors.role = 'REQUIRED';
  }
  if (startDate && !isValidLocalDate(startDate)) {
    errors.startDate = 'INVALID_DATE';
  }
  if (endDate && !isValidLocalDate(endDate)) {
    errors.endDate = 'INVALID_DATE';
  } else if (!isValidDateRange(startDate, endDate)) {
    errors.endDate = 'BEFORE_START';
  }
  if (evidenceUrl && !isValidHttpsUrl(evidenceUrl)) {
    errors.evidenceUrl = 'INVALID_HTTPS';
  }

  return { isValid: Object.keys(errors).length === 0, errors };
}

/**
 * Xây dựng payload chuẩn OpenAPI API-012: { sections, confirmedIds }.
 * - Dự án luôn mang field = "PROJECT" (tuyệt đối không tự sinh WORK_EXPERIENCE).
 * - Công nghệ trong dự án nằm trong metadata dự án, không tự tạo SKILL đã xác nhận (BR-031).
 */
export function buildProfilePutPayload({
  projects = [],
  certifications = [],
  workExperiences = [],
  githubUrl = '',
  portfolioUrl = '',
}) {
  const sections = [];
  const confirmedIds = [];

  for (const p of projects) {
    const id = p.id || generateClientUuid();
    const confirmed = Boolean(p.confirmed);
    sections.push({
      id,
      field: 'PROJECT',
      value: JSON.stringify({
        projectKey: p.projectKey || undefined,
        name: p.name.trim(),
        projectCategory: p.projectCategory || null,
        teamSize: Number(p.teamSize) || 1,
        roleName: p.roleName?.trim() || null,
        contribution: p.contribution.trim(),
        result: p.result?.trim() || null,
        evidenceUrl: p.evidenceUrl?.trim() || null,
        startDate: p.startDate?.trim() || null,
        endDate: p.endDate?.trim() || null,
        technologies: Array.isArray(p.technologies) ? p.technologies : [],
      }),
      locator: p.locator || 'manual',
      confirmed,
    });
    if (confirmed) {
      confirmedIds.push(id);
    }
  }

  for (const c of certifications) {
    const id = c.id || generateClientUuid();
    const confirmed = Boolean(c.confirmed);
    sections.push({
      id,
      field: 'CERTIFICATION',
      value: JSON.stringify({
        factKey: c.factKey || undefined,
        name: c.name.trim(),
        level: c.level?.trim() || null,
        status: c.status,
        issuer: c.issuer?.trim() || null,
        date: c.date?.trim() || null,
        evidenceUrl: c.evidenceUrl?.trim() || null,
      }),
      locator: c.locator || 'manual',
      confirmed,
    });
    if (confirmed) {
      confirmedIds.push(id);
    }
  }

  for (const w of workExperiences) {
    const id = w.id || generateClientUuid();
    const confirmed = Boolean(w.confirmed);
    sections.push({
      id,
      field: 'WORK_EXPERIENCE',
      value: JSON.stringify({
        factKey: w.factKey || undefined,
        company: w.company.trim(),
        role: w.role.trim(),
        startDate: w.startDate?.trim() || null,
        endDate: w.endDate?.trim() || null,
        description: w.description?.trim() || null,
        evidenceUrl: w.evidenceUrl?.trim() || null,
      }),
      locator: w.locator || 'manual',
      confirmed,
    });
    if (confirmed) {
      confirmedIds.push(id);
    }
  }

  const trimmedGithub = (githubUrl || '').trim();
  if (trimmedGithub) {
    const id = generateClientUuid();
    sections.push({
      id,
      field: 'GITHUB',
      value: JSON.stringify({ url: trimmedGithub, label: 'GitHub' }),
      locator: 'manual',
      confirmed: true,
    });
    confirmedIds.push(id);
  }

  const trimmedPortfolio = (portfolioUrl || '').trim();
  if (trimmedPortfolio) {
    const id = generateClientUuid();
    sections.push({
      id,
      field: 'PORTFOLIO',
      value: JSON.stringify({ url: trimmedPortfolio, label: 'Portfolio' }),
      locator: 'manual',
      confirmed: true,
    });
    confirmedIds.push(id);
  }

  return { sections, confirmedIds };
}

/**
 * Tính danh sách dữ kiện đã đạt phía client đồng bộ với Backend (BR-007 & TC-024):
 * - Chứng chỉ CHỈ được đưa vào achievedCertifications khi status === 'ACHIEVED' && confirmed === true.
 * - Chứng chỉ AWAITING_RESULT (ví dụ JLPT N3 đang chờ kết quả) và PLANNED tuyệt đối bị loại khỏi dữ kiện đã đạt.
 */
export function computeAchievedSummary({ projects = [], certifications = [], workExperiences = [] }) {
  const confirmedProjects = projects.filter((p) => Boolean(p.confirmed));
  const confirmedWorkExperiences = workExperiences.filter((w) => Boolean(w.confirmed));
  const achievedCertifications = certifications.filter(
    (c) => c.status === 'ACHIEVED' && Boolean(c.confirmed)
  );
  const nonAchievedCertifications = certifications.filter((c) => c.status !== 'ACHIEVED');
  const unconfirmedItems = [
    ...projects
      .filter((p) => !p.confirmed)
      .map((p) => ({ id: p.id, field: 'PROJECT', label: p.name })),
    ...certifications
      .filter((c) => !c.confirmed)
      .map((c) => ({
        id: c.id,
        field: 'CERTIFICATION',
        label: c.level ? `${c.name} ${c.level}` : c.name,
      })),
    ...workExperiences
      .filter((w) => !w.confirmed)
      .map((w) => ({ id: w.id, field: 'WORK_EXPERIENCE', label: `${w.company} · ${w.role}` })),
  ];

  return {
    confirmedProjects,
    confirmedWorkExperiences,
    achievedCertifications,
    nonAchievedCertifications,
    unconfirmedItems,
    totalAchievedCount:
      confirmedProjects.length + confirmedWorkExperiences.length + achievedCertifications.length,
  };
}

export function detectDraftContradictions({ projects = [], certifications = [] }) {
  const list = [];
  for (const p of projects) {
    const size = Number(p.teamSize) || 1;
    if (p.projectCategory === 'PERSONAL' && size > 1) {
      list.push({ id: p.id, field: 'PROJECT', code: 'PERSONAL_PROJECT_TEAM_SIZE_MISMATCH' });
    }
    if (p.projectCategory === 'TEAM' && size === 1) {
      list.push({ id: p.id, field: 'PROJECT', code: 'TEAM_PROJECT_SIZE_ONE' });
    }
    if (size > 1 && !(p.roleName || '').trim()) {
      list.push({ id: p.id, field: 'PROJECT', code: 'TEAM_ROLE_MISSING' });
    }
  }

  const statusesByCert = new Map();
  for (const c of certifications) {
    const key = `${(c.name || '').trim().toLowerCase()}::${(c.level || '').trim().toLowerCase()}`;
    if (!statusesByCert.has(key)) {
      statusesByCert.set(key, { firstId: c.id, statuses: new Set() });
    }
    statusesByCert.get(key).statuses.add(c.status);
  }
  for (const entry of statusesByCert.values()) {
    if (entry.statuses.has('ACHIEVED') && entry.statuses.size > 1) {
      list.push({
        id: entry.firstId,
        field: 'CERTIFICATION',
        code: 'CERTIFICATION_STATUS_CONFLICT',
      });
    }
  }
  return list;
}

/**
 * Dữ liệu giả phục vụ chế độ xem thử DEV (?demo=1) — chỉ kích hoạt trong Vite DEV.
 * Minh họa đầy đủ TC-023 (dự án nhóm, chưa có việc làm) và TC-024 (JLPT N3 đang chờ kết quả).
 */
export function createDevDemoProfileState() {
  const v1Id = '10000000-0000-4000-8000-000000000001';
  const nowIso = new Date().toISOString();
  return {
    profileVersionId: v1Id,
    revision: 1,
    etag: '"v1"',
    parentId: null,
    updatedAt: nowIso,
    target: {
      roleCode: 'BACKEND',
      level: 'INTERN',
      japaneseLevel: 'N4',
      goal: 'Chuẩn bị phỏng vấn Backend Intern bằng tiếng Nhật.',
    },
    projects: [
      {
        id: '20000000-0000-4000-8000-000000000001',
        projectKey: 'ijca-booking-demo',
        name: 'Hệ thống đặt lịch phỏng vấn IT',
        projectCategory: 'TEAM',
        teamSize: 4,
        roleName: 'Backend Developer',
        contribution:
          'Thiết kế REST API bằng Spring Boot và lược đồ PostgreSQL cho luồng đặt lịch phỏng vấn.',
        result: 'Hoàn thiện 12 endpoint và bộ kiểm thử tích hợp trên PostgreSQL.',
        evidenceUrl: 'https://github.com/example/ijca-booking-api',
        startDate: '2025-09',
        endDate: '2025-12',
        technologies: ['Java', 'Spring Boot', 'PostgreSQL'],
        confirmed: true,
        locator: 'manual',
      },
    ],
    workExperiences: [],
    certifications: [
      {
        id: '30000000-0000-4000-8000-000000000001',
        factKey: 'jlpt-n3-awaiting',
        name: 'JLPT',
        level: 'N3',
        status: 'AWAITING_RESULT',
        issuer: 'Japan Foundation / JEES',
        date: '2026-07',
        evidenceUrl: '',
        confirmed: true,
        locator: 'manual',
      },
      {
        id: '30000000-0000-4000-8000-000000000002',
        factKey: 'toeic-780-achieved',
        name: 'TOEIC',
        level: '780',
        status: 'ACHIEVED',
        issuer: 'ETS',
        date: '2025-11',
        evidenceUrl: 'https://certs.example.com/toeic-780',
        confirmed: true,
        locator: 'manual',
      },
    ],
    githubUrl: 'https://github.com/example-candidate',
    portfolioUrl: '',
    versions: [
      {
        profileVersionId: v1Id,
        revision: 1,
        parentId: null,
        current: true,
        createdAt: nowIso,
      },
    ],
  };
}
