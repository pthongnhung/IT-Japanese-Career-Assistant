/**
 * Danh mục và quy tắc kiểm tra mục tiêu ứng tuyển (T005C), đồng bộ 1:1 với
 * CareerRoleCatalog.java và CareerTargetValidationRules.java ở Backend T005A.
 */

export const GOAL_MIN_LENGTH = 5;
export const GOAL_MAX_LENGTH = 500;

export const CAREER_ROLES = Object.freeze([
  {
    code: 'BACKEND',
    labelVi: 'Backend Developer',
    labelJa: 'バックエンドエンジニア',
    keywords: 'backend java spring boot api server バックエンド',
  },
  {
    code: 'FRONTEND',
    labelVi: 'Frontend Developer',
    labelJa: 'フロントエンドエンジニア',
    keywords: 'frontend react javascript ui web フロントエンド',
  },
  {
    code: 'FULLSTACK',
    labelVi: 'Full-stack Developer',
    labelJa: 'フルスタックエンジニア',
    keywords: 'fullstack full-stack web フルスタック',
  },
  {
    code: 'MOBILE',
    labelVi: 'Mobile Developer',
    labelJa: 'モバイルエンジニア',
    keywords: 'mobile android ios flutter react native モバイル',
  },
  {
    code: 'SOFTWARE_ENGINEER',
    labelVi: 'Software Engineer',
    labelJa: 'ソフトウェアエンジニア',
    keywords: 'software engineer swe ソフトウェア',
  },
  {
    code: 'QA_QC',
    labelVi: 'QA/QC',
    labelJa: 'QA・品質保証エンジニア',
    keywords: 'qa qc tester automation quality テスト 品質保証',
  },
  {
    code: 'DEVOPS',
    labelVi: 'DevOps Engineer',
    labelJa: 'DevOpsエンジニア',
    keywords: 'devops ci cd docker kubernetes sre インフラ',
  },
  {
    code: 'CLOUD',
    labelVi: 'Cloud Engineer',
    labelJa: 'クラウドエンジニア',
    keywords: 'cloud aws gcp azure クラウド',
  },
  {
    code: 'DATA_ENGINEER',
    labelVi: 'Data Engineer',
    labelJa: 'データエンジニア',
    keywords: 'data engineer etl sql pipeline データ',
  },
  {
    code: 'AI_ML',
    labelVi: 'AI/ML Engineer',
    labelJa: 'AI・機械学習エンジニア',
    keywords: 'ai ml machine learning deep learning llm 機械学習',
  },
  {
    code: 'BUSINESS_ANALYST',
    labelVi: 'Business Analyst',
    labelJa: 'ビジネスアナリスト',
    keywords: 'ba business analyst requirement ビジネスアナリスト 要件定義',
  },
  {
    code: 'BRSE',
    labelVi: 'BrSE',
    labelJa: 'ブリッジSE（BrSE）',
    keywords: 'brse bridge se cầu nối ブリッジ',
  },
  {
    code: 'IT_COMMUNICATOR',
    labelVi: 'IT Communicator',
    labelJa: 'ITコミュニケーター',
    keywords: 'comtor communicator biên phiên dịch it コミュニケーター',
  },
  {
    code: 'SYSTEM_ENGINEER',
    labelVi: 'System Engineer',
    labelJa: 'システムエンジニア（SE）',
    keywords: 'se system engineer システムエンジニア',
  },
  {
    code: 'PROJECT_MANAGER',
    labelVi: 'Project Manager',
    labelJa: 'プロジェクトマネージャー（PM）',
    keywords: 'pm project manager quản lý dự án プロジェクトマネージャー',
  },
]);

export const ACTIVE_ROLE_CODE_SET = new Set(CAREER_ROLES.map((item) => item.code));

export const CAREER_LEVELS = Object.freeze([
  { code: 'INTERN', labelVi: 'Intern', labelJa: 'インターン' },
  { code: 'FRESHER', labelVi: 'Fresher', labelJa: 'フレッシャー' },
  { code: 'JUNIOR', labelVi: 'Junior', labelJa: 'ジュニア' },
  { code: 'MIDDLE', labelVi: 'Middle', labelJa: 'ミドル' },
  { code: 'SENIOR', labelVi: 'Senior', labelJa: 'シニア' },
]);

export const CAREER_LEVEL_CODE_SET = new Set(CAREER_LEVELS.map((item) => item.code));

export const JAPANESE_LEVELS = Object.freeze([
  { code: 'NONE', labelVi: 'Chưa có nền tảng', labelJa: '未学習' },
  { code: 'N5', labelVi: 'N5', labelJa: 'N5' },
  { code: 'N4', labelVi: 'N4', labelJa: 'N4' },
  { code: 'N3', labelVi: 'N3', labelJa: 'N3' },
  { code: 'N2', labelVi: 'N2', labelJa: 'N2' },
  { code: 'N1', labelVi: 'N1', labelJa: 'N1' },
]);

export const JAPANESE_LEVEL_CODE_SET = new Set(JAPANESE_LEVELS.map((item) => item.code));

/**
 * Ví dụ mục tiêu tham khảo theo cấp độ (UX-02).
 * Chỉ dùng để gợi ý xem trước — tuyệt đối không tự ghi đè nội dung người dùng đang nhập.
 */
export const GOAL_EXAMPLES_BY_LEVEL = Object.freeze({
  INTERN: {
    vi: [
      'Chuẩn bị phỏng vấn Backend Intern bằng tiếng Nhật.',
      'Hoàn thiện CV dự án học thuật để ứng tuyển thực tập IT tại doanh nghiệp Nhật.',
    ],
    ja: [
      'バックエンド開発のインターンに応募するため、日本語での面接を練習したいです。',
      '学校のチーム開発経験を整理し、日本企業向けインターン応募用CVを作成したいです。',
    ],
  },
  FRESHER: {
    vi: [
      'Chuẩn bị CV và luyện phỏng vấn cho vị trí Fresher tại công ty IT Nhật Bản.',
      'Rà soát cách trình bày dự án tốt nghiệp rõ ràng bằng tiếng Nhật và tiếng Việt.',
    ],
    ja: [
      '新卒エンジニアとして日本企業へ応募するため、自己PRと面接回答を整えたいです。',
      '卒業制作での担当範囲を正確に整理し、技術面接に備えたいです。',
    ],
  },
  JUNIOR: {
    vi: [
      'Đối chiếu JD và hoàn thiện CV để chuyển sang vị trí Junior Developer làm việc với khách hàng Nhật.',
      'Luyện trả lời câu hỏi về kinh nghiệm xử lý lỗi và giao tiếp nhóm bằng tiếng Nhật.',
    ],
    ja: [
      '自社開発企業のジュニア職に応募するため、実務経験とJDの適合点を確認したいです。',
      '障害対応やチーム連携の経験を日本語で分かりやすく説明できるようになりたいです。',
    ],
  },
  MIDDLE: {
    vi: [
      'Hệ thống hóa đóng góp thiết kế hệ thống và chuẩn bị phỏng vấn kỹ thuật cấp độ Middle.',
      'Hoàn thiện hồ sơ năng lực và email ứng tuyển chuyên nghiệp theo chuẩn doanh nghiệp Nhật.',
    ],
    ja: [
      '設計・開発の担当実績を整理し、ミドル層の技術面接と書類選考に備えたいです。',
      '日本企業向けの職務経歴書を見直し、応募先JDに合わせた改善点を把握したいです。',
    ],
  },
  SENIOR: {
    vi: [
      'Làm rõ tác động kỹ thuật và vai trò dẫn dắt dự án trong CV ứng tuyển vị trí Senior tại Nhật.',
      'Chuẩn bị phỏng vấn chuyên sâu về kiến trúc hệ thống và phối hợp khách hàng bằng tiếng Nhật.',
    ],
    ja: [
      'アーキテクチャ設計や技術選定の貢献を整理し、シニア職の選考対策を進めたいです。',
      '顧客折衝やチーム推進の経験を過不足なく伝える職務経歴書と面接回答を整えたいです。',
    ],
  },
  DEFAULT: {
    vi: [
      'Chuẩn bị phỏng vấn Backend Intern bằng tiếng Nhật.',
      'Rà soát hồ sơ dự án và đối chiếu kỹ năng với tin tuyển dụng IT Nhật Bản.',
    ],
    ja: [
      'バックエンド開発のインターンに応募するため、日本語での面接を練習したいです。',
      'これまでの開発経験を整理し、日本企業のIT求人に向けて応募書類を整えたいです。',
    ],
  },
});

export function getRoleLabel(roleCode, lang) {
  const found = CAREER_ROLES.find((item) => item.code === roleCode);
  if (!found) {
    return '';
  }
  return lang === 'ja' ? found.labelJa : found.labelVi;
}

export function getLevelLabel(levelCode, lang) {
  const found = CAREER_LEVELS.find((item) => item.code === levelCode);
  if (!found) {
    return '';
  }
  return lang === 'ja' ? found.labelJa : found.labelVi;
}

export function getJapaneseLevelLabel(jpCode, lang) {
  const found = JAPANESE_LEVELS.find((item) => item.code === jpCode);
  if (!found) {
    return '';
  }
  return lang === 'ja' ? found.labelJa : found.labelVi;
}

export function filterCareerRoles(query) {
  const normalized = (query || '').trim().toLowerCase();
  if (!normalized) {
    return CAREER_ROLES;
  }
  return CAREER_ROLES.filter((role) => {
    const haystack = `${role.labelVi} ${role.labelJa} ${role.keywords}`.toLowerCase();
    return haystack.includes(normalized);
  });
}

/**
 * Đếm số ký tự Unicode code point sau khi cắt khoảng trắng đầu cuối,
 * khớp chính xác với Java String.codePointCount() và PostgreSQL char_length(BTRIM(goal)).
 */
export function countGoalCodePoints(rawGoal) {
  if (typeof rawGoal !== 'string') {
    return 0;
  }
  const trimmed = rawGoal.trim();
  if (!trimmed) {
    return 0;
  }
  return Array.from(trimmed).length;
}

export function normalizeGoal(rawGoal) {
  return typeof rawGoal === 'string' ? rawGoal.trim() : '';
}

export function validateCareerTargetDraft(draft) {
  const errors = {};
  const roleCode = typeof draft?.roleCode === 'string' ? draft.roleCode.trim() : '';
  const level = typeof draft?.level === 'string' ? draft.level : '';
  const japaneseLevel = typeof draft?.japaneseLevel === 'string' ? draft.japaneseLevel : '';
  const goal = typeof draft?.goal === 'string' ? draft.goal : '';

  if (!roleCode || !ACTIVE_ROLE_CODE_SET.has(roleCode)) {
    errors.roleCode = 'REQUIRED';
  }
  if (!level || !CAREER_LEVEL_CODE_SET.has(level)) {
    errors.level = 'REQUIRED';
  }
  if (!japaneseLevel || !JAPANESE_LEVEL_CODE_SET.has(japaneseLevel)) {
    errors.japaneseLevel = 'REQUIRED';
  }

  const trimmedLen = countGoalCodePoints(goal);
  if (trimmedLen === 0) {
    errors.goal = 'REQUIRED';
  } else if (trimmedLen < GOAL_MIN_LENGTH) {
    errors.goal = 'TOO_SHORT';
  } else if (trimmedLen > GOAL_MAX_LENGTH) {
    errors.goal = 'TOO_LONG';
  }

  return {
    isValid: Object.keys(errors).length === 0,
    errors,
    trimmedGoalLength: trimmedLen,
  };
}

export function getGoalExamples(levelCode, lang) {
  const bucket = GOAL_EXAMPLES_BY_LEVEL[levelCode] || GOAL_EXAMPLES_BY_LEVEL.DEFAULT;
  return lang === 'ja' ? bucket.ja : bucket.vi;
}
