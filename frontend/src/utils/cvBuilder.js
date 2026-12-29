/**
 * Tiện ích và dữ liệu mẫu trong bộ nhớ cho T010 (FR-CV-003, BR-007, BR-008, BR-016, TC-037, TC-038).
 * - Chỉ sử dụng dữ liệu giả trong DEV (?demo=1), tuyệt đối không chứa dữ liệu cá nhân thật.
 * - Mọi phép tính/lắp ráp đều thực hiện thuần trong bộ nhớ, tách biệt dự án học tập với kinh nghiệm
 *   và loại bỏ dữ kiện chưa xác nhận / chứng chỉ đang chờ kết quả.
 */

export const TEMPLATE_BILINGUAL_ID = '00000000-0000-4000-a000-000000000001';
export const TEMPLATE_RIREKISHO_JA_ID = '00000000-0000-4000-a000-000000000002';
export const TEMPLATE_SHOKUMU_JA_ID = '00000000-0000-4000-a000-000000000003';
export const TEMPLATE_DEPRECATED_ID = '00000000-0000-4000-a000-000000000004';

export const MAX_CV_NAME_CODE_POINTS = 100;

export const DEMO_TEMPLATES = [
  {
    id: TEMPLATE_BILINGUAL_ID,
    code: 'it-standard-bilingual-v1',
    nameVi: 'IT Chuẩn Song Ngữ v1',
    nameJa: 'IT標準バイリンガル v1',
    descriptionVi: 'Bố cục CV IT gọn gàng, hỗ trợ đầy đủ tiếng Việt và tiếng Nhật.',
    descriptionJa: 'ベトナム語・日本語の両方に対応した標準IT向け履歴書テンプレート。',
    supportsVi: true,
    supportsJa: true,
    supportedLanguages: ['vi', 'ja'],
    status: 'PUBLISHED',
    version: 1,
    replacementTemplateId: null,
  },
  {
    id: TEMPLATE_RIREKISHO_JA_ID,
    code: 'rirekisho-jp-v1',
    nameVi: 'Rirekisho (Nhật) v1',
    nameJa: '履歴書（日本語専用）v1',
    descriptionVi: 'Mẫu Rirekisho chuẩn tuyển dụng Nhật Bản. Chỉ hỗ trợ tiếng Nhật (JA).',
    descriptionJa: '日本就職向け履歴書フォーマット。日本語（JA）のみ対応。',
    supportsVi: false,
    supportsJa: true,
    supportedLanguages: ['ja'],
    status: 'PUBLISHED',
    version: 1,
    replacementTemplateId: null,
  },
  {
    id: TEMPLATE_SHOKUMU_JA_ID,
    code: 'shokumu-jp-v1',
    nameVi: 'Shokumu Keirekisho v1',
    nameJa: '職務経歴書（日本語専用）v1',
    descriptionVi: 'Mẫu trình bày dự án và kỹ năng kỹ thuật chuẩn Nhật. Chỉ hỗ trợ tiếng Nhật (JA).',
    descriptionJa: 'プロジェクト実績と技術スキルを整理する職務経歴書。日本語（JA）のみ対応。',
    supportsVi: false,
    supportsJa: true,
    supportedLanguages: ['ja'],
    status: 'PUBLISHED',
    version: 1,
    replacementTemplateId: null,
  },
  {
    id: TEMPLATE_DEPRECATED_ID,
    code: 'it-legacy-v0',
    nameVi: 'Mẫu IT Cũ v0 (Ngừng phát hành)',
    nameJa: '旧ITテンプレート v0（提供終了）',
    descriptionVi: 'Mẫu cũ đã ngừng phát hành — hệ thống sẽ đề xuất nâng cấp lên IT Chuẩn Song Ngữ v1.',
    descriptionJa: '提供終了した旧テンプレートです。IT標準バイリンガル v1 への切替を提案します。',
    supportsVi: true,
    supportsJa: true,
    supportedLanguages: ['vi', 'ja'],
    status: 'DEPRECATED',
    version: 0,
    replacementTemplateId: TEMPLATE_BILINGUAL_ID,
  },
];

export const DEMO_PROFILE_VERSIONS = [
  {
    id: '11111111-1111-4111-8111-111111111101',
    rev: 2,
    labelVi: 'Hồ sơ v2 (Đã xác nhận 3 dữ kiện chuẩn)',
    labelJa: 'プロフィール v2（確認済み根拠3件）',
    candidateAliasVi: 'Ứng viên Mẫu IJCA',
    candidateAliasJa: 'デモ候補者 IJCA',
    projects: [
      {
        sourceId: '22222222-2222-4222-8222-222222222201',
        projectKey: 'proj-lms',
        name: 'Hệ thống quản lý học tập (LMS Backend)',
        projectCategory: 'ACADEMIC',
        teamSize: 4,
        roleName: 'Backend Developer',
        contribution: 'Thiết kế API REST bằng Java 21, Spring Boot và PostgreSQL cho 12 endpoint CRUD.',
        result: 'Đạt 90% độ phủ kiểm thử tự động trong đồ án môn học.',
        evidenceUrl: 'https://github.com/demo-student/lms-backend',
        startDate: '2025-09',
        endDate: '2025-12',
        confirmed: true,
        locator: 'project:proj-lms',
      },
      {
        sourceId: '22222222-2222-4222-8222-222222222202',
        projectKey: 'proj-unconfirmed',
        name: 'Dự án nháp chưa xác nhận',
        projectCategory: 'PERSONAL',
        teamSize: 1,
        roleName: 'Developer',
        contribution: 'Chưa xác nhận bởi chủ hồ sơ.',
        result: null,
        evidenceUrl: null,
        startDate: '2025-01',
        endDate: '2025-02',
        confirmed: false,
        locator: 'project:proj-unconfirmed',
      },
    ],
    workExperiences: [],
    certifications: [
      {
        sourceId: '33333333-3333-4333-8333-333333333301',
        name: 'TOEIC',
        level: '780',
        status: 'ACHIEVED',
        issuer: 'ETS',
        date: '2025-05',
        evidenceUrl: null,
        confirmed: true,
        locator: 'manual:cert',
      },
      {
        sourceId: '33333333-3333-4333-8333-333333333302',
        name: 'JLPT',
        level: 'N3',
        status: 'AWAITING_RESULT',
        issuer: 'JEES',
        date: '2025-12',
        evidenceUrl: null,
        confirmed: true,
        locator: 'manual:cert',
      },
    ],
    facts: [
      {
        sourceId: '44444444-4444-4444-8444-444444444401',
        field: 'SKILL',
        factKey: 'skill.java',
        value: 'Java 21, Spring Boot, PostgreSQL',
        sourceType: 'SELF_DECLARED',
        locator: 'manual:skills',
        confirmed: true,
      },
      {
        sourceId: '44444444-4444-4444-8444-444444444402',
        field: 'SKILL',
        factKey: 'skill.rust',
        value: 'Rust (chưa xác nhận)',
        sourceType: 'IMPORTED_DOCUMENT',
        locator: 'cv:page1',
        confirmed: false,
      },
      {
        sourceId: '44444444-4444-4444-8444-444444444403',
        field: 'TECHNOLOGY',
        factKey: 'tech.k8s',
        value: 'Kubernetes (chỉ từ repo)',
        sourceType: 'GITHUB',
        locator: 'github:repo',
        confirmed: true,
      },
    ],
  },
  {
    id: '11111111-1111-4111-8111-111111111102',
    rev: 1,
    labelVi: 'Hồ sơ v1 (Chưa xác nhận dữ kiện nào)',
    labelJa: 'プロフィール v1（確認済みデータ0件）',
    candidateAliasVi: 'Ứng viên Mẫu IJCA',
    candidateAliasJa: 'デモ候補者 IJCA',
    projects: [],
    workExperiences: [],
    certifications: [
      {
        sourceId: '33333333-3333-4333-8333-333333333399',
        name: 'JLPT',
        level: 'N3',
        status: 'AWAITING_RESULT',
        issuer: 'JEES',
        date: '2025-12',
        evidenceUrl: null,
        confirmed: true,
        locator: 'manual:cert',
      },
    ],
    facts: [
      {
        sourceId: '44444444-4444-4444-8444-444444444499',
        field: 'SKILL',
        factKey: 'skill.unconfirmed',
        value: 'Java (chưa xác nhận)',
        sourceType: 'SELF_DECLARED',
        locator: 'manual:skills',
        confirmed: false,
      },
    ],
  },
];

export const DEMO_APPROVED_JDS = [
  {
    id: '55555555-5555-4555-8555-555555555501',
    rev: 2,
    labelVi: 'Java Backend Engineer — Tokyo (JD v2)',
    labelJa: 'Javaバックエンドエンジニア — 東京（JD v2）',
    requirements: ['MUST: Java 21 / Spring Boot', 'PREFERRED: PostgreSQL SELECT & JOIN'],
  },
  {
    id: '55555555-5555-4555-8555-555555555502',
    rev: 2,
    labelVi: 'BrSE Java — Fukuoka (JD v2)',
    labelJa: '福岡BrSE Java案件（JD v2）',
    requirements: ['MUST: Spring Boot REST API', 'PREFERRED: Giao tiếp tiếng Nhật N3+'],
  },
];

export function countCodePoints(text) {
  if (!text) {
    return 0;
  }
  return Array.from(text).length;
}

export function templateSupportsLang(template, taskLang) {
  if (!template) {
    return false;
  }
  if (taskLang === 'vi') {
    return Boolean(template.supportsVi);
  }
  if (taskLang === 'ja') {
    return Boolean(template.supportsJa);
  }
  return false;
}

export function getTemplateLocalizedName(template, uiLang) {
  if (!template) {
    return '';
  }
  if (template.name) {
    return template.name;
  }
  return uiLang === 'ja' ? template.nameJa || template.nameVi : template.nameVi || template.nameJa;
}

export function getTemplateLocalizedDescription(template, uiLang) {
  if (!template) {
    return '';
  }
  if (template.description) {
    return template.description;
  }
  return uiLang === 'ja'
    ? template.descriptionJa || template.descriptionVi
    : template.descriptionVi || template.descriptionJa;
}

export function assembleCvContentFromProfile(profile, jd, template, taskLang) {
  const confirmedProjects = [];
  const confirmedWork = [];
  const achievedCertifications = [];
  const confirmedFacts = [];
  let excludedUnconfirmedCount = 0;
  let excludedPendingCertificationCount = 0;

  for (const p of profile?.projects || []) {
    if (!p.confirmed) {
      excludedUnconfirmedCount += 1;
      continue;
    }
    confirmedProjects.push({ ...p });
  }

  for (const w of profile?.workExperiences || []) {
    if (!w.confirmed) {
      excludedUnconfirmedCount += 1;
      continue;
    }
    confirmedWork.push({ ...w });
  }

  for (const c of profile?.certifications || []) {
    if (!c.confirmed) {
      excludedUnconfirmedCount += 1;
      continue;
    }
    if (String(c.status || '').toUpperCase() !== 'ACHIEVED') {
      excludedPendingCertificationCount += 1;
      continue;
    }
    achievedCertifications.push({ ...c, status: 'ACHIEVED' });
  }

  for (const f of profile?.facts || []) {
    const field = String(f.field || '').toUpperCase();
    if (field === 'PROJECT' || field === 'WORK_EXPERIENCE' || field === 'CERTIFICATION') {
      continue;
    }
    if (!f.confirmed || field === 'TECHNOLOGY') {
      excludedUnconfirmedCount += 1;
      continue;
    }
    confirmedFacts.push({ ...f, field });
  }

  const totalConfirmed =
    confirmedProjects.length +
    confirmedWork.length +
    achievedCertifications.length +
    confirmedFacts.length;

  return {
    schemaVersion: 1,
    taskLang,
    templateCode: template?.code || 'unknown',
    profileVersionId: profile?.id || null,
    profileRev: profile?.rev || 1,
    jdVersionId: jd?.id || null,
    jdRev: jd?.rev || null,
    jdRequirementSummaries: jd?.requirements ? [...jd.requirements] : [],
    projects: confirmedProjects,
    workExperiences: confirmedWork,
    achievedCertifications,
    confirmedFacts,
    confirmedFactCount: totalConfirmed,
    excludedUnconfirmedCount,
    excludedPendingCertificationCount,
  };
}

let demoCounter = 1;

function nextDemoUuid(prefix) {
  const seq = String(demoCounter++).padStart(12, '0');
  return `${prefix}-0000-4000-8000-${seq}`;
}

export function createDemoCvRecord({
  name,
  profile,
  jd,
  template,
  taskLang,
  parentVersion = null,
}) {
  const trimmedName = String(name || '').trim();
  const len = countCodePoints(trimmedName);
  if (len < 1 || len > MAX_CV_NAME_CODE_POINTS) {
    return {
      ok: false,
      error: {
        status: 422,
        code: 'VALIDATION_FAILED',
        fields: ['name'],
      },
    };
  }

  if (!template) {
    return {
      ok: false,
      error: {
        status: 404,
        code: 'CV_TEMPLATE_NOT_FOUND',
        fields: ['templateId'],
      },
    };
  }

  if (template.status === 'DEPRECATED') {
    const replacement = DEMO_TEMPLATES.find((item) => item.id === template.replacementTemplateId);
    const fields = ['templateId'];
    if (replacement) {
      fields.push(`replacementTemplateId:${replacement.id}`);
      fields.push(`replacementTemplateCode:${replacement.code}`);
    }
    return {
      ok: false,
      error: {
        status: 409,
        code: 'TEMPLATE_DEPRECATED',
        fields,
        replacementTemplateId: replacement?.id || null,
        replacementTemplateCode: replacement?.code || null,
      },
    };
  }

  if (!templateSupportsLang(template, taskLang)) {
    return {
      ok: false,
      error: {
        status: 422,
        code: 'TEMPLATE_LANGUAGE_UNSUPPORTED',
        fields: ['templateId', 'taskLang'],
      },
    };
  }

  const assembled = assembleCvContentFromProfile(profile, jd, template, taskLang);
  if (assembled.confirmedFactCount === 0) {
    return {
      ok: false,
      error: {
        status: 422,
        code: 'PROFILE_NO_CONFIRMED_FACTS',
        fields: ['profileVersionId'],
      },
    };
  }

  const now = new Date().toISOString();
  const cvId = nextDemoUuid('90000001');
  const versionId = nextDemoUuid('90000002');

  return {
    ok: true,
    record: {
      cvId,
      versionId,
      currentVersionId: versionId,
      rev: 1,
      name: trimmedName,
      templateId: template.id,
      templateCode: template.code,
      templateVersion: template.version,
      taskLang,
      profileVersionId: profile.id,
      profileRev: profile.rev,
      jdVersionId: jd?.id || null,
      jdRev: jd?.rev || null,
      parentId: parentVersion?.versionId || parentVersion?.currentVersionId || null,
      copiedFromCvId: parentVersion?.cvId || null,
      confirmedFactCount: assembled.confirmedFactCount,
      excludedUnconfirmedCount: assembled.excludedUnconfirmedCount,
      excludedPendingCertificationCount: assembled.excludedPendingCertificationCount,
      content: assembled,
      createdAt: now,
      updatedAt: now,
    },
  };
}
