/**
 * Bộ quy tắc đối chiếu năng lực theo bằng chứng cục bộ cho chế độ xem thử DEV (?demo=1)
 * và định dạng hiển thị tỷ lệ bao phủ theo ngôn ngữ (T009, FR-JD-002, BR-007, BR-014, TC-051, TC-052).
 *
 * Bảo đảm đồng bộ hoàn toàn với JdEvidenceMatchingEngine.java:
 * - Trọng số: MUST = 2, PREFERRED = 1, UNCLEAR = 0 (loại khỏi cả tử và mẫu).
 * - Mức đáp ứng: MET = 1, PARTIAL = 0.5 (chỉ khi nêu rõ phần có căn cứ và phần thiếu),
 *   NEEDS_VERIFICATION = 0, MISSING_EVIDENCE = 0, UNCLEAR = null.
 * - Không suy SQL từ PostgreSQL, Java từ JavaScript, kỹ năng từ danh sách công nghệ,
 *   việc làm từ dự án học tập, hay chứng chỉ đã đỗ từ AWAITING_RESULT / tự khai mục tiêu.
 * - Làm tròn 1 chữ số thập phân CHỈ ở tầng hiển thị giao diện (83,3% VI · 83.3% JA).
 */

export const JD_MATCH_RULE_VERSION = 'jd-match-v1';

const JLPT_PATTERN = /(?:JLPT\s*|日本語能力試験\s*)?(N[1-5])(?![A-Za-z0-9])/i;
const WORK_EXPERIENCE_PATTERN =
  /(実務経験|業務経験|就業経験|kinh\s+nghiệm\s+(?:làm\s+việc|đi\s+làm|thực\s+tế|công\s+ty)|work\s+experience|professional\s+experience|commercial\s+experience|\d+\s*(?:年以上|năm\s+kinh\s+nghiệm\s+làm\s+việc|years?\s+of\s+(?:work|professional)\s+experience))/i;

const SKILL_SPECS = [
  { code: 'SPRING_BOOT', displayName: 'Spring Boot', pattern: /(?<![A-Za-z0-9])spring\s*boot(?![A-Za-z0-9])/i },
  { code: 'JAVA', displayName: 'Java', pattern: /(?<![A-Za-z0-9])java(?![A-Za-z0-9])/i },
  { code: 'JAVASCRIPT', displayName: 'JavaScript', pattern: /(?<![A-Za-z0-9])javascript(?![A-Za-z0-9])/i },
  { code: 'TYPESCRIPT', displayName: 'TypeScript', pattern: /(?<![A-Za-z0-9])typescript(?![A-Za-z0-9])/i },
  { code: 'SQL', displayName: 'SQL', pattern: /(?<![A-Za-z0-9])sql(?![A-Za-z0-9])/i },
  { code: 'POSTGRESQL', displayName: 'PostgreSQL', pattern: /(?<![A-Za-z0-9])postgres(?:ql)?(?![A-Za-z0-9])/i },
  { code: 'MYSQL', displayName: 'MySQL', pattern: /(?<![A-Za-z0-9])mysql(?![A-Za-z0-9])/i },
  { code: 'REACT', displayName: 'React', pattern: /(?<![A-Za-z0-9])react(?:js|\.js)?(?![A-Za-z0-9])/i },
  { code: 'PYTHON', displayName: 'Python', pattern: /(?<![A-Za-z0-9])python(?![A-Za-z0-9])/i },
  { code: 'GO', displayName: 'Go', pattern: /(?<![A-Za-z0-9])golang(?![A-Za-z0-9])|Go言語/i },
  { code: 'DOCKER', displayName: 'Docker', pattern: /(?<![A-Za-z0-9])docker(?![A-Za-z0-9])/i },
  { code: 'KUBERNETES', displayName: 'Kubernetes', pattern: /(?<![A-Za-z0-9])(?:kubernetes|k8s)(?![A-Za-z0-9])/i },
  { code: 'AWS', displayName: 'AWS', pattern: /(?<![A-Za-z0-9])aws(?![A-Za-z0-9])/i },
  { code: 'GIT', displayName: 'Git', pattern: /(?<![A-Za-z0-9])git(?:hub|lab)?(?![A-Za-z0-9])/i },
  { code: 'REST_API', displayName: 'REST API', pattern: /(?<![A-Za-z0-9])rest(?:ful)?\s*api(?![A-Za-z0-9])/i },
  { code: 'LINUX', displayName: 'Linux', pattern: /(?<![A-Za-z0-9])linux(?![A-Za-z0-9])/i },
  { code: 'TAILWIND', displayName: 'Tailwind CSS', pattern: /(?<![A-Za-z0-9])tailwind(?:\s*css)?(?![A-Za-z0-9])/i },
];

const SQL_SUB_CLAUSES = [
  { label: 'SELECT', pattern: /(?<![A-Za-z0-9_])select(?![A-Za-z0-9_])/i },
  { label: 'JOIN', pattern: /(?<![A-Za-z0-9_])(?:left\s+|inner\s+|outer\s+)?join(?![A-Za-z0-9_])/i },
  { label: 'GROUP BY', pattern: /(?<![A-Za-z0-9_])group\s+by(?![A-Za-z0-9_])/i },
  { label: 'INDEX', pattern: /(?<![A-Za-z0-9_])index(?:es|ing)?(?![A-Za-z0-9_])/i },
  { label: 'TRANSACTION', pattern: /(?<![A-Za-z0-9_])transaction(?:s)?(?![A-Za-z0-9_])/i },
  { label: 'SUBQUERY', pattern: /(?<![A-Za-z0-9_])subquer(?:y|ies)(?![A-Za-z0-9_])/i },
  { label: 'WINDOW FUNCTION', pattern: /(?<![A-Za-z0-9_])window\s+function(?:s)?(?![A-Za-z0-9_])/i },
];

export const SAMPLE_JD_T009_TC051 =
  '[MUST]\nJavaの基礎知識は必須です。\n[PREFERRED]\nSQL（SELECT / JOIN）を使ったクエリ作成を歓迎します。\n';

export function createDemoProfilePreset(preset = 'tc051') {
  if (preset === 'empty') {
    return {
      profileVersionId: 'demo-profile-empty-v1',
      profileRev: 1,
      targetId: 'demo-target-v1',
      targetRev: 1,
      targetJapaneseLevel: 'N4',
      projects: [],
      workExperiences: [],
      certifications: [],
      facts: [],
    };
  }
  return {
    profileVersionId: 'demo-profile-v1',
    profileRev: 1,
    targetId: 'demo-target-v1',
    targetRev: 1,
    targetJapaneseLevel: 'N2', // Tự khai mục tiêu: KHÔNG được biến thành đã đỗ JLPT N2
    projects: [
      {
        id: 'demo-proj-1',
        projectKey: 'course-portal',
        name: 'Hệ thống quản lý môn học (Dự án học tập)',
        projectCategory: 'ACADEMIC',
        contribution: 'Xây dựng giao diện quản lý bằng JavaScript và kết nối PostgreSQL',
        result: null,
        technologies: ['Docker', 'Spring Boot'],
        confirmed: true,
        locator: 'project:course-portal',
      },
    ],
    workExperiences: [],
    certifications: [
      {
        id: 'demo-cert-n3',
        name: 'JLPT',
        level: 'N3',
        status: 'AWAITING_RESULT',
        confirmed: true,
        locator: 'manual:certs',
      },
    ],
    facts: [
      {
        id: 'demo-fact-java',
        field: 'SKILL',
        factKey: 'java-core',
        label: 'Java (Đã xác nhận)',
        value: '{"name":"Java","detail":"Lập trình hướng đối tượng Java 21"}',
        sourceType: 'SELF_DECLARED',
        locator: 'manual:skills',
        confirmed: true,
      },
      {
        id: 'demo-fact-sql-select',
        field: 'SKILL',
        factKey: 'sql-select',
        label: 'SQL: SELECT cơ bản (Đã xác nhận)',
        value: '{"name":"SQL","detail":"Viết truy vấn SELECT cơ bản trên bảng đơn"}',
        sourceType: 'SELF_DECLARED',
        locator: 'manual:skills',
        confirmed: true,
      },
      {
        id: 'demo-fact-pg',
        field: 'SKILL',
        factKey: 'postgresql',
        label: 'PostgreSQL (Đã xác nhận)',
        value: '{"name":"PostgreSQL","detail":"Cài đặt và sao lưu dữ liệu"}',
        sourceType: 'SELF_DECLARED',
        locator: 'manual:skills',
        confirmed: true,
      },
      {
        id: 'demo-fact-aws-unverified',
        field: 'TECHNOLOGY',
        factKey: 'aws-tech',
        label: 'AWS (Danh sách công nghệ GitHub)',
        value: '{"name":"AWS"}',
        sourceType: 'GITHUB',
        locator: 'github:repo',
        confirmed: false,
      },
    ],
  };
}

/**
 * Định dạng tỷ lệ bao phủ CHỈ làm tròn 1 chữ số thập phân ở giao diện.
 * score === null -> "N/A" (không bao giờ trả 0%).
 */
export function formatMatchPercent(score, uiLang = 'vi') {
  if (score === null || score === undefined || !Number.isFinite(Number(score))) {
    return 'N/A';
  }
  const locale = uiLang === 'ja' ? 'ja-JP' : 'vi-VN';
  const formatted = new Intl.NumberFormat(locale, {
    minimumFractionDigits: 1,
    maximumFractionDigits: 1,
  }).format(Number(score));
  return `${formatted}%`;
}

export function formatMatchNumber(value, uiLang = 'vi') {
  if (value === null || value === undefined || !Number.isFinite(Number(value))) {
    return '0';
  }
  const locale = uiLang === 'ja' ? 'ja-JP' : 'vi-VN';
  return new Intl.NumberFormat(locale, {
    minimumFractionDigits: 0,
    maximumFractionDigits: 2,
  }).format(Number(value));
}

function jlptRank(level) {
  switch (String(level || '').trim().toUpperCase()) {
    case 'N5':
      return 1;
    case 'N4':
      return 2;
    case 'N3':
      return 3;
    case 'N2':
      return 4;
    case 'N1':
      return 5;
    default:
      return 0;
  }
}

function extractRequiredJlpt(text) {
  if (!text) return null;
  const m = text.match(JLPT_PATTERN);
  return m ? m[1].toUpperCase() : null;
}

function detectSkills(text) {
  if (!text) return [];
  return SKILL_SPECS.filter((spec) => spec.pattern.test(text));
}

function detectSqlSubClauses(text) {
  if (!text) return [];
  return SQL_SUB_CLAUSES.filter((c) => c.pattern.test(text)).map((c) => c.label);
}

function computePriorityRank(category, status) {
  if (category === 'MUST') {
    if (status === 'MISSING_EVIDENCE' || status === 'NEEDS_VERIFICATION') return 1;
    if (status === 'PARTIAL') return 2;
    if (status === 'MET') return 6;
    return 5;
  }
  if (category === 'PREFERRED') {
    if (status === 'MISSING_EVIDENCE' || status === 'NEEDS_VERIFICATION') return 3;
    if (status === 'PARTIAL') return 4;
    if (status === 'MET') return 7;
    return 5;
  }
  return 5;
}

function indexProfile(profile) {
  const confirmedEntries = [];
  const unverifiedEntries = [];
  const confirmedWork = [];
  const unconfirmedWork = [];
  const confirmedProjects = [];
  const certifications = [];

  for (const project of profile?.projects || []) {
    const contributionText = `${project.contribution || ''} ${project.result || ''}`.trim();
    const projCitation = {
      sourceId: project.id,
      sourceType: 'PROJECT',
      field: 'PROJECT',
      label: project.name,
      locator: project.locator || `project:${project.projectKey}`,
      confirmed: Boolean(project.confirmed),
      status: project.projectCategory || null,
    };
    if (project.confirmed) {
      confirmedProjects.push(project);
      if (contributionText) {
        confirmedEntries.push({ citation: projCitation, text: contributionText });
      }
    } else if (contributionText) {
      unverifiedEntries.push({ citation: projCitation, text: contributionText });
    }

    if (Array.isArray(project.technologies) && project.technologies.length > 0) {
      const techText = project.technologies.join(', ');
      unverifiedEntries.push({
        citation: {
          sourceId: project.id,
          sourceType: 'PROJECT',
          field: 'TECHNOLOGY',
          label: `${project.name} (${techText})`,
          locator: project.locator || `project:${project.projectKey}`,
          confirmed: false,
          status: 'UNVERIFIED_TECH_LIST',
        },
        text: techText,
      });
    }
  }

  for (const work of profile?.workExperiences || []) {
    const workText = `${work.company || ''} ${work.role || ''} ${work.description || ''}`.trim();
    const workCitation = {
      sourceId: work.id,
      sourceType: 'WORK_EXPERIENCE',
      field: 'WORK_EXPERIENCE',
      label: `${work.company || ''} - ${work.role || ''}`.trim(),
      locator: work.locator || 'manual',
      confirmed: Boolean(work.confirmed),
      status: null,
    };
    if (work.confirmed) {
      confirmedWork.push({ citation: workCitation, text: workText });
      confirmedEntries.push({ citation: workCitation, text: workText });
    } else {
      unconfirmedWork.push({ citation: workCitation, text: workText });
      unverifiedEntries.push({ citation: workCitation, text: workText });
    }
  }

  for (const cert of profile?.certifications || []) {
    const label = cert.level ? `${cert.name} ${cert.level}` : cert.name;
    const certText = `${cert.name || ''} ${cert.level || ''}`.trim();
    const certCitation = {
      sourceId: cert.id,
      sourceType: 'CERTIFICATION',
      field: 'CERTIFICATION',
      label,
      locator: cert.locator || 'manual',
      confirmed: Boolean(cert.confirmed),
      status: cert.status,
    };
    certifications.push({
      citation: certCitation,
      jlptLevel: extractRequiredJlpt(certText),
      status: cert.status,
      confirmed: Boolean(cert.confirmed),
    });
    if (cert.confirmed && String(cert.status).toUpperCase() === 'ACHIEVED') {
      confirmedEntries.push({ citation: certCitation, text: certText });
    } else {
      unverifiedEntries.push({ citation: certCitation, text: certText });
    }
  }

  for (const fact of profile?.facts || []) {
    const field = String(fact.field || '').toUpperCase();
    if (field === 'WORK_EXPERIENCE' || field === 'CERTIFICATION' || field === 'PROJECT') {
      continue;
    }
    const text = `${fact.factKey || ''} ${fact.value || ''}`.trim();
    const citation = {
      sourceId: fact.id,
      sourceType: fact.sourceType || 'SELF_DECLARED',
      field,
      label: fact.label || fact.factKey,
      locator: fact.locator || 'manual',
      confirmed: Boolean(fact.confirmed),
      status: null,
    };
    if (field === 'TECHNOLOGY' || field === 'GITHUB') {
      unverifiedEntries.push({
        citation: { ...citation, confirmed: false, status: 'UNVERIFIED_TECH_LIST' },
        text,
      });
    } else if (fact.confirmed) {
      confirmedEntries.push({ citation, text });
    } else {
      unverifiedEntries.push({ citation, text });
    }
  }

  return {
    confirmedEntries,
    unverifiedEntries,
    confirmedWork,
    unconfirmedWork,
    confirmedProjects,
    certifications,
    findConfirmed(spec) {
      return confirmedEntries.filter((e) => spec.pattern.test(e.text));
    },
    findUnverified(spec) {
      return unverifiedEntries.filter((e) => spec.pattern.test(e.text));
    },
  };
}

function evaluateOneRequirement(req, seq, index, targetJapaneseLevel, ja) {
  const category = req.category;
  const weight = category === 'MUST' ? 2 : category === 'PREFERRED' ? 1 : 0;
  const criterion = req.text || req.criterion || '';
  const quote = req.quote || '';
  const searchCorpus = `${criterion}\n${quote}`;

  if (category === 'UNCLEAR') {
    return {
      itemId: `demo-match-item-${seq}`,
      jdRequirementId: req.id || `demo-req-${seq}`,
      seq,
      category,
      weight,
      criterion,
      quote,
      status: 'UNCLEAR',
      fulfillment: null,
      priorityRank: computePriorityRank(category, 'UNCLEAR'),
      reason: ja
        ? '要件の基準が明確でないため、カバレッジ計算の分子・分母から除外しました。'
        : 'Tiêu chí chưa rõ mức yêu cầu nên được loại khỏi cả tử số và mẫu số.',
      matchedPart: null,
      missingPart: null,
      verificationQuestion: ja
        ? `募集要項の「${criterion}」について、期待される具体水準を採用担当へ確認するか、ご自身の関連実績を補足できますか？`
        : `Với mục chưa rõ "${criterion}", bạn muốn xác minh mức kỳ vọng cụ thể từ nhà tuyển dụng hay bổ sung thêm bằng chứng liên quan?`,
      preparationAction: ja
        ? '要件の詳細を確認し、明確になった時点で再照合してください。'
        : 'Làm rõ mức yêu cầu cụ thể rồi đối chiếu lại.',
      evidences: [],
      hiddenDueToDeletedSource: false,
    };
  }

  if (WORK_EXPERIENCE_PATTERN.test(searchCorpus)) {
    const reqSkills = detectSkills(searchCorpus);
    const confirmedHits = index.confirmedWork
      .filter((w) => reqSkills.length === 0 || reqSkills.some((s) => s.pattern.test(w.text)))
      .map((w) => w.citation);
    if (confirmedHits.length > 0) {
      return {
        itemId: `demo-match-item-${seq}`,
        jdRequirementId: req.id || `demo-req-${seq}`,
        seq,
        category,
        weight,
        criterion,
        quote,
        status: 'MET',
        fulfillment: 1,
        priorityRank: computePriorityRank(category, 'MET'),
        reason: ja
          ? '確認済みの実務経験データにより要件を満たしています。'
          : 'Có bằng chứng kinh nghiệm làm việc chính thức đã xác nhận đáp ứng yêu cầu.',
        matchedPart: null,
        missingPart: null,
        verificationQuestion: null,
        preparationAction: null,
        evidences: confirmedHits,
        hiddenDueToDeletedSource: false,
      };
    }

    const hasOnlyProjects = index.confirmedProjects.length > 0;
    return {
      itemId: `demo-match-item-${seq}`,
      jdRequirementId: req.id || `demo-req-${seq}`,
      seq,
      category,
      weight,
      criterion,
      quote,
      status: 'MISSING_EVIDENCE',
      fulfillment: 0,
      priorityRank: computePriorityRank(category, 'MISSING_EVIDENCE'),
      reason: hasOnlyProjects
        ? ja
          ? '学習・個人・チームプロジェクトのみが確認されており、実務経験としては自動変換しません。'
          : 'Hồ sơ hiện chỉ có dự án học tập/cá nhân/nhóm; hệ thống không tự biến dự án thành kinh nghiệm làm việc chính thức.'
        : ja
          ? 'プロフィール内に確認済みの実務経験の根拠が見つかりませんでした。'
          : 'Chưa tìm thấy bằng chứng kinh nghiệm làm việc chính thức đã xác nhận trong hồ sơ.',
      matchedPart: null,
      missingPart: ja ? '確認済みの実務経験' : 'Kinh nghiệm làm việc chính thức đã xác nhận',
      verificationQuestion: ja
        ? 'アルバイト・インターン・正社員などの実務経験が別にある場合、プロフィールに根拠付きで追加しますか？'
        : 'Bạn có kinh nghiệm thực tập hoặc làm việc chính thức nào chưa cập nhật vào hồ sơ không?',
      preparationAction: ja
        ? '実務経験がある場合は期間・担当内容を追加するか、プロジェクト実績での代替説明を準備してください。'
        : 'Bổ sung kinh nghiệm thực tập/làm việc nếu có, hoặc chuẩn bị cách trình bày dự án thực tế phù hợp.',
      evidences: [],
      hiddenDueToDeletedSource: false,
    };
  }

  const requiredJlpt = extractRequiredJlpt(criterion) || extractRequiredJlpt(quote);
  if (requiredJlpt) {
    const reqRank = jlptRank(requiredJlpt);
    const achieved = index.certifications
      .filter((c) => c.jlptLevel && c.confirmed && String(c.status).toUpperCase() === 'ACHIEVED' && jlptRank(c.jlptLevel) >= reqRank)
      .map((c) => c.citation);
    if (achieved.length > 0) {
      return {
        itemId: `demo-match-item-${seq}`,
        jdRequirementId: req.id || `demo-req-${seq}`,
        seq,
        category,
        weight,
        criterion,
        quote,
        status: 'MET',
        fulfillment: 1,
        priorityRank: computePriorityRank(category, 'MET'),
        reason: ja
          ? `確認済み・取得済みのJLPT資格により ${requiredJlpt} 要件を満たしています。`
          : `Có chứng chỉ JLPT đã đạt và đã xác nhận đáp ứng mức ${requiredJlpt}.`,
        matchedPart: null,
        missingPart: null,
        verificationQuestion: null,
        preparationAction: null,
        evidences: achieved,
        hiddenDueToDeletedSource: false,
      };
    }

    const awaitingOrUnverified = index.certifications
      .filter((c) => c.jlptLevel && jlptRank(c.jlptLevel) >= reqRank && (!c.confirmed || String(c.status).toUpperCase() !== 'ACHIEVED'))
      .map((c) => c.citation);
    if (awaitingOrUnverified.length > 0) {
      return {
        itemId: `demo-match-item-${seq}`,
        jdRequirementId: req.id || `demo-req-${seq}`,
        seq,
        category,
        weight,
        criterion,
        quote,
        status: 'NEEDS_VERIFICATION',
        fulfillment: 0,
        priorityRank: computePriorityRank(category, 'NEEDS_VERIFICATION'),
        reason: ja
          ? `JLPT ${requiredJlpt} 相当の記載はありますが、結果待ち・予定または未確認のため合格済みとはみなしません。`
          : `Hồ sơ có mục JLPT ${requiredJlpt} ở trạng thái chờ kết quả, dự kiến hoặc chưa xác nhận nên không tính là đã đỗ.`,
        matchedPart: null,
        missingPart: ja ? `JLPT ${requiredJlpt} 合格済み証明` : `Bằng chứng đã đỗ JLPT ${requiredJlpt}`,
        verificationQuestion: ja
          ? `JLPT ${requiredJlpt} の公式合格結果が確定している場合、ステータスを取得済み・確認済みに更新できますか？`
          : `Bạn đã có kết quả chính thức đỗ JLPT ${requiredJlpt} chưa để cập nhật và xác nhận trong hồ sơ?`,
        preparationAction: ja
          ? '公式結果を受け取り次第、取得済み資格として根拠URLまたは証明書情報とともに登録してください。'
          : 'Khi có kết quả chính thức, cập nhật trạng thái đã đạt kèm nguồn chứng nhận.',
        evidences: awaitingOrUnverified,
        hiddenDueToDeletedSource: false,
      };
    }

    const selfDeclaredMeets = targetJapaneseLevel && jlptRank(targetJapaneseLevel) >= reqRank;
    return {
      itemId: `demo-match-item-${seq}`,
      jdRequirementId: req.id || `demo-req-${seq}`,
      seq,
      category,
      weight,
      criterion,
      quote,
      status: 'MISSING_EVIDENCE',
      fulfillment: 0,
      priorityRank: computePriorityRank(category, 'MISSING_EVIDENCE'),
      reason: selfDeclaredMeets
        ? ja
          ? `目標設定の自己申告レベル（${targetJapaneseLevel}）は確認済み合格資格とはみなさないため、根拠不足として扱います。`
          : `Trình độ tiếng Nhật tự khai ở mục tiêu (${targetJapaneseLevel}) không được tính là đã đỗ JLPT ${requiredJlpt}; hồ sơ chưa có chứng chỉ đã đạt.`
        : ja
          ? `プロフィール内に確認済み・取得済みのJLPT ${requiredJlpt} の根拠が見つかりませんでした。`
          : `Chưa tìm thấy bằng chứng chứng chỉ JLPT ${requiredJlpt} đã đạt và được xác nhận trong hồ sơ.`,
      matchedPart: null,
      missingPart: `JLPT ${requiredJlpt}`,
      verificationQuestion: ja
        ? `JLPT ${requiredJlpt} 相当の公式資格をお持ちの場合、プロフィールへ追加して確認しますか？`
        : `Bạn đã có chứng chỉ JLPT ${requiredJlpt} chính thức để bổ sung vào hồ sơ chưa?`,
      preparationAction: ja
        ? `JLPT ${requiredJlpt} の取得計画または日本語面接対策を優先して準備してください。`
        : `Chuẩn bị kế hoạch thi JLPT ${requiredJlpt} hoặc bổ sung bằng chứng giao tiếp tiếng Nhật nếu đã có.`,
      evidences: [],
      hiddenDueToDeletedSource: false,
    };
  }

  let requiredSkills = detectSkills(criterion);
  if (requiredSkills.length === 0) {
    requiredSkills = detectSkills(quote);
  }

  if (requiredSkills.length === 1 && requiredSkills[0].code === 'SQL') {
    const requiredClauses = detectSqlSubClauses(searchCorpus);
    if (requiredClauses.length >= 2) {
      const confirmedSql = index.findConfirmed(requiredSkills[0]);
      const unverifiedSql = index.findUnverified(requiredSkills[0]);
      const matchedClauses = [];
      const missingClauses = [];
      const matchedEvidences = new Map();

      for (const clauseLabel of requiredClauses) {
        const spec = SQL_SUB_CLAUSES.find((c) => c.label === clauseLabel);
        const hits = confirmedSql.filter((e) => spec.pattern.test(e.text));
        if (hits.length > 0) {
          matchedClauses.push(clauseLabel);
          hits.forEach((h) => matchedEvidences.set(h.citation.sourceId, h.citation));
        } else {
          missingClauses.push(clauseLabel);
        }
      }

      if (matchedClauses.length > 0 && missingClauses.length === 0) {
        return {
          itemId: `demo-match-item-${seq}`,
          jdRequirementId: req.id || `demo-req-${seq}`,
          seq,
          category,
          weight,
          criterion,
          quote,
          status: 'MET',
          fulfillment: 1,
          priorityRank: computePriorityRank(category, 'MET'),
          reason: ja
            ? `確認済みのSQL根拠により ${matchedClauses.join('・')} のすべてを満たしています。`
            : `Có bằng chứng SQL đã xác nhận bao phủ đủ: ${matchedClauses.join(', ')}.`,
          matchedPart: matchedClauses.join(', '),
          missingPart: null,
          verificationQuestion: null,
          preparationAction: null,
          evidences: Array.from(matchedEvidences.values()),
          hiddenDueToDeletedSource: false,
        };
      }

      if (matchedClauses.length > 0) {
        const matchedText = matchedClauses.join(', ');
        const missingText = missingClauses.join(', ');
        return {
          itemId: `demo-match-item-${seq}`,
          jdRequirementId: req.id || `demo-req-${seq}`,
          seq,
          category,
          weight,
          criterion,
          quote,
          status: 'PARTIAL',
          fulfillment: 0.5,
          priorityRank: computePriorityRank(category, 'PARTIAL'),
          reason: ja
            ? `SQLのうち ${matchedText} は確認済み根拠がありますが、${missingText} の根拠が未確認のため部分一致（0.5）としました。`
            : `Đã có bằng chứng xác nhận phần ${matchedText}, nhưng chưa có bằng chứng cho phần ${missingText} nên tính đáp ứng một phần (0,5).`,
          matchedPart: matchedText,
          missingPart: missingText,
          verificationQuestion: ja
            ? `SQLの ${missingText} を使った実装経験や課題実績があれば、根拠付きで補足できますか？`
            : `Bạn đã từng thực hành SQL phần ${missingText} trong dự án hoặc bài tập nào để bổ sung bằng chứng chưa?`,
          preparationAction: ja
            ? `SQL（${missingText}）の練習クエリ・実例を整理し、プロフィールに根拠を追加してください。`
            : `Ôn tập và bổ sung ví dụ thực hành SQL phần ${missingText} vào hồ sơ nếu đã có.`,
          evidences: Array.from(matchedEvidences.values()),
          hiddenDueToDeletedSource: false,
        };
      }

      if (unverifiedSql.length > 0) {
        return {
          itemId: `demo-match-item-${seq}`,
          jdRequirementId: req.id || `demo-req-${seq}`,
          seq,
          category,
          weight,
          criterion,
          quote,
          status: 'NEEDS_VERIFICATION',
          fulfillment: 0,
          priorityRank: computePriorityRank(category, 'NEEDS_VERIFICATION'),
          reason: ja
            ? 'SQL関連の記載は未確認データまたは技術一覧にのみ存在するため、確認後にのみ計上します。'
            : 'Hồ sơ chỉ có mục SQL chưa xác nhận hoặc nằm trong danh sách công nghệ nên cần xác minh trước khi tính điểm.',
          matchedPart: null,
          missingPart: `SQL (${requiredClauses.join(', ')})`,
          verificationQuestion: ja
            ? `未確認のSQL項目（${requiredClauses.join('・')}）について、具体的な実装内容を確定できますか？`
            : `Bạn có thể xác nhận rõ mức độ thực hành SQL (${requiredClauses.join(', ')}) trong hồ sơ không?`,
          preparationAction: ja
            ? 'プロフィールでSQLの具体的な活用範囲を確認済みにしてください。'
            : 'Xác nhận cụ thể phạm vi SQL trong hồ sơ.',
          evidences: unverifiedSql.map((e) => e.citation),
          hiddenDueToDeletedSource: false,
        };
      }

      return {
        itemId: `demo-match-item-${seq}`,
        jdRequirementId: req.id || `demo-req-${seq}`,
        seq,
        category,
        weight,
        criterion,
        quote,
        status: 'MISSING_EVIDENCE',
        fulfillment: 0,
        priorityRank: computePriorityRank(category, 'MISSING_EVIDENCE'),
        reason: ja
          ? 'プロフィールに確認済みのSQL根拠がありません（PostgreSQL等の名称のみからSQL能力を自動推測しません）。'
          : 'Chưa tìm thấy bằng chứng SQL đã xác nhận trong hồ sơ (hệ thống không tự suy SQL từ tên công cụ như PostgreSQL).',
        matchedPart: null,
        missingPart: `SQL (${requiredClauses.join(', ')})`,
        verificationQuestion: ja
          ? `SQL（${requiredClauses.join('・')}）を使用した経験がある場合、具体的な根拠をプロフィールへ追加しますか？`
          : `Bạn đã từng sử dụng SQL (${requiredClauses.join(', ')}) ở dự án hoặc môn học nào để bổ sung bằng chứng chưa?`,
        preparationAction: ja
          ? `SQLの ${requiredClauses.join('・')} に関する実践例を準備してください。`
          : `Chuẩn bị ví dụ thực hành SQL (${requiredClauses.join(', ')}) và cập nhật bằng chứng vào hồ sơ.`,
        evidences: [],
        hiddenDueToDeletedSource: false,
      };
    }
  }

  if (requiredSkills.length >= 2) {
    const matchedNames = [];
    const missingNames = [];
    const matchedEvidences = new Map();
    const unverifiedEvidences = new Map();

    for (const spec of requiredSkills) {
      const confirmed = index.findConfirmed(spec);
      if (confirmed.length > 0) {
        matchedNames.push(spec.displayName);
        confirmed.forEach((h) => matchedEvidences.set(h.citation.sourceId, h.citation));
      } else {
        missingNames.push(spec.displayName);
        index.findUnverified(spec).forEach((u) => unverifiedEvidences.set(u.citation.sourceId, u.citation));
      }
    }

    if (missingNames.length === 0) {
      return {
        itemId: `demo-match-item-${seq}`,
        jdRequirementId: req.id || `demo-req-${seq}`,
        seq,
        category,
        weight,
        criterion,
        quote,
        status: 'MET',
        fulfillment: 1,
        priorityRank: computePriorityRank(category, 'MET'),
        reason: ja
          ? `確認済み根拠により ${matchedNames.join('・')} のすべてを満たしています。`
          : `Có bằng chứng đã xác nhận đáp ứng đủ: ${matchedNames.join(', ')}.`,
        matchedPart: matchedNames.join(', '),
        missingPart: null,
        verificationQuestion: null,
        preparationAction: null,
        evidences: Array.from(matchedEvidences.values()),
        hiddenDueToDeletedSource: false,
      };
    }

    if (matchedNames.length > 0) {
      return {
        itemId: `demo-match-item-${seq}`,
        jdRequirementId: req.id || `demo-req-${seq}`,
        seq,
        category,
        weight,
        criterion,
        quote,
        status: 'PARTIAL',
        fulfillment: 0.5,
        priorityRank: computePriorityRank(category, 'PARTIAL'),
        reason: ja
          ? `${matchedNames.join('・')} は確認済み根拠がありますが、${missingNames.join('・')} の根拠が不足しているため部分一致（0.5）としました。`
          : `Đã có bằng chứng xác nhận phần ${matchedNames.join(', ')}, còn thiếu bằng chứng cho phần ${missingNames.join(', ')} nên tính một phần (0,5).`,
        matchedPart: matchedNames.join(', '),
        missingPart: missingNames.join(', '),
        verificationQuestion: ja
          ? `${missingNames.join('・')} に関する実践経験がある場合、プロフィールに根拠を追加できますか？`
          : `Bạn đã có trải nghiệm thực hành với ${missingNames.join(', ')} để bổ sung bằng chứng vào hồ sơ chưa?`,
        preparationAction: ja
          ? `${missingNames.join('・')} の学習・実践例を準備し、根拠を補足してください。`
          : `Ưu tiên bổ sung thực hành hoặc bằng chứng cho ${missingNames.join(', ')}.`,
        evidences: Array.from(matchedEvidences.values()),
        hiddenDueToDeletedSource: false,
      };
    }

    if (unverifiedEvidences.size > 0) {
      return {
        itemId: `demo-match-item-${seq}`,
        jdRequirementId: req.id || `demo-req-${seq}`,
        seq,
        category,
        weight,
        criterion,
        quote,
        status: 'NEEDS_VERIFICATION',
        fulfillment: 0,
        priorityRank: computePriorityRank(category, 'NEEDS_VERIFICATION'),
        reason: ja
          ? `${missingNames.join('・')} は未確認データまたは技術一覧にのみ記載されているため、確認前には計上しません。`
          : `${missingNames.join(', ')} chỉ mới xuất hiện ở dữ kiện chưa xác nhận hoặc danh sách công nghệ nên cần xác minh trước khi tính điểm.`,
        matchedPart: null,
        missingPart: missingNames.join(', '),
        verificationQuestion: ja
          ? `未確認項目の ${missingNames.join('・')} について、ご自身が直接担当した内容を確定できますか？`
          : `Bạn có thể xác nhận phần đóng góp cá nhân thực tế với ${missingNames.join(', ')} trong hồ sơ không?`,
        preparationAction: ja
          ? `プロフィールで ${missingNames.join('・')} の根拠を確認済みにして再照合してください。`
          : `Xác nhận bằng chứng thực tế của ${missingNames.join(', ')} trong hồ sơ rồi đối chiếu lại.`,
        evidences: Array.from(unverifiedEvidences.values()),
        hiddenDueToDeletedSource: false,
      };
    }
  }

  if (requiredSkills.length === 1) {
    const spec = requiredSkills[0];
    const confirmed = index.findConfirmed(spec);
    if (confirmed.length > 0) {
      return {
        itemId: `demo-match-item-${seq}`,
        jdRequirementId: req.id || `demo-req-${seq}`,
        seq,
        category,
        weight,
        criterion,
        quote,
        status: 'MET',
        fulfillment: 1,
        priorityRank: computePriorityRank(category, 'MET'),
        reason: ja
          ? `確認済みの根拠により ${spec.displayName} 要件を満たしています。`
          : `Có bằng chứng đã xác nhận đáp ứng yêu cầu về ${spec.displayName}.`,
        matchedPart: spec.displayName,
        missingPart: null,
        verificationQuestion: null,
        preparationAction: null,
        evidences: confirmed.map((c) => c.citation),
        hiddenDueToDeletedSource: false,
      };
    }

    const unverified = index.findUnverified(spec);
    if (unverified.length > 0) {
      return {
        itemId: `demo-match-item-${seq}`,
        jdRequirementId: req.id || `demo-req-${seq}`,
        seq,
        category,
        weight,
        criterion,
        quote,
        status: 'NEEDS_VERIFICATION',
        fulfillment: 0,
        priorityRank: computePriorityRank(category, 'NEEDS_VERIFICATION'),
        reason: ja
          ? `${spec.displayName} は未確認項目または技術一覧にのみ存在するため、確認済みの個人スキルとしては計上しません。`
          : `${spec.displayName} hiện chỉ nằm ở dữ kiện chưa xác nhận hoặc danh sách công nghệ, nên chưa được tính là kỹ năng cá nhân đã xác nhận.`,
        matchedPart: null,
        missingPart: spec.displayName,
        verificationQuestion: ja
          ? `${spec.displayName} について、ご自身が直接実装した内容を確認済みとしてプロフィールに確定しますか？`
          : `Bạn đã trực tiếp triển khai phần nào với ${spec.displayName} và có muốn xác nhận dữ kiện này trong hồ sơ không?`,
        preparationAction: ja
          ? `プロフィールで ${spec.displayName} の根拠を確認済みに更新してから再照合してください。`
          : `Xác nhận rõ đóng góp cá nhân với ${spec.displayName} trong hồ sơ rồi đối chiếu lại.`,
        evidences: unverified.map((u) => u.citation),
        hiddenDueToDeletedSource: false,
      };
    }

    return {
      itemId: `demo-match-item-${seq}`,
      jdRequirementId: req.id || `demo-req-${seq}`,
      seq,
      category,
      weight,
      criterion,
      quote,
      status: 'MISSING_EVIDENCE',
      fulfillment: 0,
      priorityRank: computePriorityRank(category, 'MISSING_EVIDENCE'),
      reason: ja
        ? `プロフィール内に ${spec.displayName} の確認済み根拠がまだ記録されていません。`
        : `Chưa tìm thấy bằng chứng đã xác nhận cho ${spec.displayName} trong phiên bản hồ sơ này.`,
      matchedPart: null,
      missingPart: spec.displayName,
      verificationQuestion: ja
        ? `${spec.displayName} を使った学習や開発経験がある場合、根拠を添えてプロフィールへ追加しますか？`
        : `Bạn đã từng học hoặc làm dự án với ${spec.displayName} để bổ sung bằng chứng vào hồ sơ chưa?`,
      preparationAction: ja
        ? `${spec.displayName} の実践例を整理するか、基礎学習タスクを準備してください。`
        : `Bổ sung bằng chứng nếu bạn đã có kinh nghiệm với ${spec.displayName}, hoặc đưa vào danh sách cần ôn luyện.`,
      evidences: [],
      hiddenDueToDeletedSource: false,
    };
  }

  // Tiêu chí tự do sau chỉnh sửa
  const needle = criterion.trim().toLowerCase();
  const freeConfirmed =
    needle.length >= 3
      ? index.confirmedEntries.filter((e) => e.text.toLowerCase().includes(needle)).map((e) => e.citation)
      : [];
  if (freeConfirmed.length > 0) {
    return {
      itemId: `demo-match-item-${seq}`,
      jdRequirementId: req.id || `demo-req-${seq}`,
      seq,
      category,
      weight,
      criterion,
      quote,
      status: 'MET',
      fulfillment: 1,
      priorityRank: computePriorityRank(category, 'MET'),
      reason: ja
        ? '確認済みプロフィール根拠が要件内容と一致しています。'
        : 'Có bằng chứng đã xác nhận trong hồ sơ khớp với tiêu chí đã duyệt.',
      matchedPart: criterion,
      missingPart: null,
      verificationQuestion: null,
      preparationAction: null,
      evidences: freeConfirmed,
      hiddenDueToDeletedSource: false,
    };
  }

  return {
    itemId: `demo-match-item-${seq}`,
    jdRequirementId: req.id || `demo-req-${seq}`,
    seq,
    category,
    weight,
    criterion,
    quote,
    status: 'MISSING_EVIDENCE',
    fulfillment: 0,
    priorityRank: computePriorityRank(category, 'MISSING_EVIDENCE'),
    reason: ja
      ? `「${criterion}」を裏付ける確認済み根拠がプロフィールに見つかりませんでした。`
      : `Chưa tìm thấy bằng chứng đã xác nhận trong hồ sơ cho tiêu chí "${criterion}".`,
    matchedPart: null,
    missingPart: criterion,
    verificationQuestion: ja
      ? `「${criterion}」に関する経験・実績をお持ちの場合、根拠付きでプロフィールへ追記しますか？`
      : `Bạn có trải nghiệm hoặc bằng chứng nào liên quan đến "${criterion}" để bổ sung vào hồ sơ không?`,
    preparationAction: ja
      ? `「${criterion}」に対応する具体的な根拠または学習計画を準備してください。`
      : `Bổ sung bằng chứng hoặc lên kế hoạch chuẩn bị cho tiêu chí "${criterion}".`,
    evidences: [],
    hiddenDueToDeletedSource: false,
  };
}

export function evaluateLocalDemoMatch({
  jdVersion,
  profileSnapshot,
  feedbackLang = 'vi',
}) {
  const ja = feedbackLang === 'ja';
  const index = indexProfile(profileSnapshot);
  const requirements = Array.isArray(jdVersion?.requirements) ? jdVersion.requirements : [];

  let numerator = 0;
  let denominator = 0;
  const items = requirements.map((req, idx) => {
    const item = evaluateOneRequirement(
      req,
      idx + 1,
      index,
      profileSnapshot?.targetJapaneseLevel,
      ja
    );
    if (item.category !== 'UNCLEAR' && item.fulfillment !== null) {
      denominator += item.weight;
      numerator += item.weight * item.fulfillment;
    }
    return item;
  });

  items.sort((a, b) => a.priorityRank - b.priorityRank || a.seq - b.seq);

  const score = denominator > 0 ? Number(((numerator * 100) / denominator).toFixed(4)) : null;
  const insufficientData = score === null;
  let insufficientDataReason = null;
  if (insufficientData) {
    insufficientDataReason =
      items.length === 0
        ? ja
          ? '承認済み要件が0件のため、カバレッジを算出できません（N/A）。'
          : 'Chưa có yêu cầu nào được duyệt (0 mục) nên không thể tính tỷ lệ bao phủ (N/A).'
        : ja
          ? '明確な必須・歓迎要件がなく要確認項目のみのため、0%ではなくN/Aを表示します。確認質問に回答後に再照合してください。'
          : 'Không có yêu cầu bắt buộc hoặc ưu tiên rõ ràng (chỉ có mục chưa rõ) nên hiển thị N/A thay vì 0%. Hãy xác minh thêm rồi đối chiếu lại.';
  }

  return {
    matchId: `demo-match-${Date.now().toString(36)}`,
    jdVersionId: jdVersion?.jdVersionId || 'demo-jd-v2',
    jdRootId: jdVersion?.rootId || jdVersion?.jdVersionId || 'demo-jd-v1',
    jdRev: jdVersion?.rev || 2,
    profileVersionId: profileSnapshot?.profileVersionId || 'demo-profile-v1',
    profileRev: profileSnapshot?.profileRev || 1,
    targetId: profileSnapshot?.targetId || 'demo-target-v1',
    targetRev: profileSnapshot?.targetRev || 1,
    ruleVersion: JD_MATCH_RULE_VERSION,
    numerator,
    denominator,
    score,
    insufficientData,
    insufficientDataReason,
    stale: false,
    sourceDeleted: false,
    hidden: false,
    rerunRequired: false,
    staleReasons: [],
    metCount: items.filter((i) => i.status === 'MET').length,
    partialCount: items.filter((i) => i.status === 'PARTIAL').length,
    needsVerificationCount: items.filter((i) => i.status === 'NEEDS_VERIFICATION').length,
    missingEvidenceCount: items.filter((i) => i.status === 'MISSING_EVIDENCE').length,
    unclearCount: items.filter((i) => i.status === 'UNCLEAR').length,
    items,
    createdAt: new Date().toISOString(),
  };
}
