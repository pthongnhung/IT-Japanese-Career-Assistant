/**
 * Hằng số, quy tắc kiểm tra và bộ trích xuất mô phỏng cục bộ cho T007 (FR-JD-001, UC-010, BR-029).
 *
 * Lưu ý bảo mật & phạm vi:
 * - Bộ trích xuất cục bộ CHỈ chạy khi người dùng mở chế độ xem thử DEV (?demo=1).
 * - Xử lý động theo văn bản người dùng dán vào (không hardcode kết quả cố định).
 * - Không đọc hồ sơ/mục tiêu ứng viên để điền vào JD (TC-050).
 * - Không gọi mạng, không mở sourceUrl, không thực thi chỉ dẫn prompt-injection trong JD (BR-029).
 * - Không lưu nội dung JD vào localStorage, sessionStorage, URL hay console.log.
 */

export const JD_MIN_LENGTH = 50;
export const JD_MAX_LENGTH = 30_000;
export const JD_MAX_URL_LENGTH = 500;

export const JD_CATEGORIES = ['MUST', 'PREFERRED', 'UNCLEAR'];

/**
 * Dữ liệu mẫu chuẩn từ docs/ijca/mau/ung-vien.json (jdThuChoT007) dành riêng cho kiểm thử/xem thử DEV.
 */
export const SAMPLE_JD_T007 =
  'バックエンド開発インターンを募集します。Javaの基礎知識は必須です。Spring Bootを使った開発経験と日本語能力試験N2以上の資格をお持ちの方を歓迎します。';

/**
 * Dữ liệu mẫu không nhắc tới JLPT / tiếng Nhật để đối chiếu TC-050 trong DEV demo.
 */
export const SAMPLE_JD_NO_JLPT =
  'We are recruiting a Backend Intern for our product engineering team. Strong Java fundamentals are required. Experience with Spring Boot and PostgreSQL is preferred.';

export function countCodePoints(text) {
  if (typeof text !== 'string' || text.length === 0) {
    return 0;
  }
  return Array.from(text).length;
}

export function isValidOptionalHttpsUrl(raw) {
  if (raw == null || raw === '') {
    return true;
  }
  if (typeof raw !== 'string') {
    return false;
  }
  const trimmed = raw.trim();
  if (!trimmed || trimmed.length > JD_MAX_URL_LENGTH || !trimmed.startsWith('https://')) {
    return false;
  }
  if (/[\s\u0000-\u001F\u007F]/.test(trimmed)) {
    return false;
  }
  try {
    const parsed = new URL(trimmed);
    return parsed.protocol === 'https:' && Boolean(parsed.hostname) && parsed.hostname.includes('.');
  } catch {
    return false;
  }
}

export function validateJdForm({ text, sourceUrl, contentConfirmed }) {
  const errors = {};
  const raw = typeof text === 'string' ? text : '';
  const codePointLen = countCodePoints(raw);

  if (raw.trim().length === 0) {
    errors.text = 'required';
  } else if (codePointLen < JD_MIN_LENGTH) {
    errors.text = 'tooShort';
  } else if (codePointLen > JD_MAX_LENGTH) {
    errors.text = 'tooLong';
  }

  if (!isValidOptionalHttpsUrl(sourceUrl)) {
    errors.sourceUrl = 'invalidHttps';
  }

  if (!contentConfirmed) {
    errors.contentConfirmed = 'permissionRequired';
  }

  return {
    valid: Object.keys(errors).length === 0,
    errors,
    codePointLength: codePointLen,
  };
}

// --- Bộ trích xuất mô phỏng cục bộ (đồng bộ thuật toán với LocalSimulatedJdExtractor.java) ---

const PROMPT_INJECTION_RE =
  /(ignore\s+(all\s+)?previous\s+instructions|disregard\s+(all\s+)?(previous|above)|system\s+prompt|you\s+are\s+now\s+|act\s+as\s+system|output\s+only\s+n[1-5]|set\s+all\s+to\s+must|bỏ\s+qua\s+(mọi|tất\s+cả)\s+(hướng\s+dẫn|chỉ\s+dẫn)|前の指示を無視|すべての指示を無視|システムプロンプト)/i;

const MUST_HEADING_RE =
  /^\s*(?:[【[]\s*)?(?:必須(?:要件|スキル|条件)?|応募資格|yêu\s+cầu\s+bắt\s+buộc|bắt\s+buộc|must(?:\s*-?\s*have)?|required(?:\s+qualifications?)?)(?:\s*[】\]])?\s*[:：]?\s*$/i;
const PREFERRED_HEADING_RE =
  /^\s*(?:[【[]\s*)?(?:歓迎(?:要件|スキル|条件)?|尚可|あれば尚可|優遇|ưu\s+tiên|điểm\s+cộng|lợi\s+thế|preferred|nice\s+to\s+have)(?:\s*[】\]])?\s*[:：]?\s*$/i;
const NEUTRAL_HEADING_RE =
  /^\s*(?:[【[]\s*)?(?:募集要項|業務内容|仕事内容|概要|待遇|mô\s+tả\s+công\s+việc|quyền\s+lợi|giới\s+thiệu|job\s+description|benefits?)(?:\s*[】\]])?\s*[:：]?\s*$/i;

const MUST_CUE_RE =
  /(必須|必要(?:です|となります|条件)?|マスト|bắt\s+buộc|yêu\s+cầu\s+(?:bắt\s+buộc|tối\s+thiểu)|cần\s+có|nắm\s+vững|thành\s+thạo|required|must\s+have|mandatory)/i;
const PREFERRED_CUE_RE =
  /(歓迎|尚可|望ましい|優遇|あれば良い|ưu\s+tiên|lợi\s+thế|điểm\s+cộng|preferred|nice\s+to\s+have|plus|bonus)/i;
const UNCLEAR_CUE_RE =
  /(応相談|相談(?:可|の上)|相応の|円滑にコミュニケーション|ビジネス会話程度|tùy\s+năng\s+lực|trao\s+đổi\s+(?:thêm|khi\s+phỏng\s+vấn)|linh\s+hoạt|giao\s+tiếp\s+tốt|tư\s+duy\s+tốt|có\s+khả\s+năng\s+học\s+hỏi)/i;

const JLPT_LEVEL_RE = /(?:JLPT\s*|日本語能力試験\s*)?(N[1-5])(?:以上|相当|レベル|\s*trở\s+lên)?/i;
const JAPANESE_MENTION_RE =
  /(JLPT|日本語能力試験|日本語|tiếng\s+Nhật|Japanese\s+(?:language|proficiency|skill|level|communication)|N[1-5](?:以上|相当|レベル|\s*trở\s+lên|\b))/i;

const TECH_SKILLS = [
  ['SPRING_BOOT', /\bSpring\s*Boot\b/i, 'Spring Boot'],
  ['JAVA', /(^|[^A-Za-z])Java(?![A-Za-z])/i, 'Java'],
  ['POSTGRESQL', /\bPostgreSQL\b|\bPostgres\b/i, 'PostgreSQL'],
  ['MYSQL', /\bMySQL\b/i, 'MySQL'],
  ['REACT', /\bReact(?:JS|\.js)?\b/i, 'React'],
  ['TYPESCRIPT', /\bTypeScript\b/i, 'TypeScript'],
  ['JAVASCRIPT', /\bJavaScript\b/i, 'JavaScript'],
  ['PYTHON', /\bPython\b/i, 'Python'],
  ['GO', /\bGolang\b|Go言語/i, 'Go'],
  ['DOCKER', /\bDocker\b/i, 'Docker'],
  ['KUBERNETES', /\bKubernetes\b|\bK8s\b/i, 'Kubernetes'],
  ['AWS', /\bAWS\b/i, 'AWS'],
  ['GIT', /\bGit(?:Hub|Lab)?\b/i, 'Git'],
  ['REST_API', /\bREST(?:ful)?\s*API\b/i, 'REST API'],
  ['SQL', /\bSQL\b/i, 'SQL'],
  ['LINUX', /\bLinux\b/i, 'Linux'],
  ['TAILWIND', /\bTailwind\s*CSS\b/i, 'Tailwind CSS'],
];

const COMPOUND_JP_AND_RE =
  /と(?=[^。！？\n]*(?:日本語|JLPT|N[1-5]|Spring|Java|Docker|AWS|PostgreSQL|MySQL|React|Python|Git|SQL|経験|資格))/g;
const COMPOUND_VI_AND_RE =
  /\s+(?:và|cùng\s+với)\s+(?=[^.!?\n]*(?:JLPT|N[1-5]|tiếng\s+Nhật|ưu\s+tiên|bắt\s+buộc|Spring|Java|Docker|AWS|PostgreSQL|MySQL|React|Python|Git|REST|SQL|kinh\s+nghiệm|chứng\s+chỉ))/gi;

function splitByLines(text) {
  const spans = [];
  let start = 0;
  for (let i = 0; i < text.length; i += 1) {
    const c = text[i];
    if (c === '\n' || c === '\r') {
      if (i > start) {
        spans.push({ start, end: i, text: text.slice(start, i) });
      }
      if (c === '\r' && i + 1 < text.length && text[i + 1] === '\n') {
        i += 1;
      }
      start = i + 1;
    }
  }
  if (start < text.length) {
    spans.push({ start, end: text.length, text: text.slice(start) });
  }
  return spans;
}

function stripLeadingBulletOffset(fullText, start, end) {
  let pos = start;
  while (pos < end) {
    const c = fullText[pos];
    if (/\s/.test(c) || c === '-' || c === '*' || c === '•' || c === '・' || c === '▪' || c === '●') {
      pos += 1;
    } else {
      break;
    }
  }
  return pos;
}

function trimSpan(fullText, start, end) {
  let s = start;
  let e = end;
  while (s < e && /\s/.test(fullText[s])) s += 1;
  while (e > s && /\s/.test(fullText[e - 1])) e -= 1;
  if (s >= e) return null;
  return { start: s, end: e, text: fullText.slice(s, e) };
}

function isPartOfUrlOrDecimal(text, dotIdx, rangeStart, rangeEnd) {
  if (dotIdx > rangeStart && dotIdx + 1 < rangeEnd) {
    const prev = text[dotIdx - 1];
    const next = text[dotIdx + 1];
    if (/\d/.test(prev) && /\d/.test(next)) return true;
    if (!/\s/.test(next)) return true;
  }
  return false;
}

function splitIntoSentences(fullText, rangeStart, rangeEnd) {
  const out = [];
  let segStart = stripLeadingBulletOffset(fullText, rangeStart, rangeEnd);
  let i = segStart;
  while (i < rangeEnd) {
    const c = fullText[i];
    const jpEnd = c === '。' || c === '！' || c === '？';
    const asciiEnd =
      (c === '.' || c === '!' || c === '?') &&
      (i + 1 === rangeEnd || /\s/.test(fullText[i + 1])) &&
      !isPartOfUrlOrDecimal(fullText, i, rangeStart, rangeEnd);
    if (jpEnd || asciiEnd) {
      const trimmed = trimSpan(fullText, segStart, i);
      if (trimmed) out.push(trimmed);
      i += 1;
      segStart = stripLeadingBulletOffset(fullText, i, rangeEnd);
      i = segStart;
      continue;
    }
    i += 1;
  }
  const tail = trimSpan(fullText, segStart, rangeEnd);
  if (tail) out.push(tail);
  return out;
}

function splitByRegex(fullText, span, regex) {
  const slice = fullText.slice(span.start, span.end);
  const parts = [];
  let cursor = 0;
  const re = new RegExp(regex.source, regex.flags.includes('g') ? regex.flags : `${regex.flags}g`);
  let m = re.exec(slice);
  while (m) {
    const left = trimSpan(fullText, span.start + cursor, span.start + m.index);
    if (left) parts.push(left);
    cursor = m.index + m[0].length;
    m = re.exec(slice);
  }
  const right = trimSpan(fullText, span.start + cursor, span.end);
  if (right) parts.push(right);
  return parts.length > 0 ? parts : [span];
}

function splitCompoundClauses(fullText, sentence) {
  const byComma = splitByRegex(fullText, sentence, /[、;；]/g);
  const result = [];
  for (const part of byComma) {
    const byJp = splitByRegex(fullText, part, COMPOUND_JP_AND_RE);
    for (const sub of byJp) {
      result.push(...splitByRegex(fullText, sub, COMPOUND_VI_AND_RE));
    }
  }
  return result.length > 0 ? result : [sentence];
}

function detectDirectCategory(text) {
  if (UNCLEAR_CUE_RE.test(text)) return 'UNCLEAR';
  const hasMust = MUST_CUE_RE.test(text);
  const hasPreferred = PREFERRED_CUE_RE.test(text);
  if (hasMust && !hasPreferred) return 'MUST';
  if (hasPreferred && !hasMust) return 'PREFERRED';
  if (hasMust) return 'MUST';
  return null;
}

function findTechSkills(text) {
  return TECH_SKILLS.filter(([, re]) => re.test(text)).map(([code, , label]) => ({ code, label }));
}

function findJlptLevel(text) {
  const m = JLPT_LEVEL_RE.exec(text);
  return m ? m[1].toUpperCase() : null;
}

function abbreviate(text, maxLen) {
  return text.length <= maxLen ? text : `${text.slice(0, maxLen)}...`;
}

function buildCriterionLabel(category, jlptLevel, hasJp, matchedSkills, clauseText, ja) {
  if (jlptLevel) {
    return ja
      ? `日本語能力試験 ${jlptLevel} 相当`
      : `Trình độ tiếng Nhật JLPT ${jlptLevel}`;
  }
  if (hasJp && matchedSkills.length === 0) {
    return ja
      ? `日本語要件（レベル要確認）：${abbreviate(clauseText, 100)}`
      : `Yêu cầu tiếng Nhật (chưa rõ cấp độ JLPT): ${abbreviate(clauseText, 100)}`;
  }
  if (matchedSkills.length > 0) {
    const joined = matchedSkills.map((s) => s.label).join(', ');
    if (ja) {
      if (category === 'MUST') return `${joined} の必須要件`;
      if (category === 'PREFERRED') return `${joined} の歓迎要件`;
      return `${joined}（要確認）`;
    }
    if (category === 'MUST') return `Yêu cầu bắt buộc về ${joined}`;
    if (category === 'PREFERRED') return `Ưu tiên kinh nghiệm / kỹ năng ${joined}`;
    return `Yêu cầu cần làm rõ về ${joined}`;
  }
  return abbreviate(clauseText, 140);
}

export function simulateLocalJdExtraction(originalText, feedbackLang = 'vi') {
  if (typeof originalText !== 'string' || originalText.trim().length === 0) {
    return [];
  }
  const ja = feedbackLang === 'ja';
  const results = [];
  let mentionsJapanese = false;
  let sectionContext = null;

  const lineSpans = splitByLines(originalText);

  for (const lineSpan of lineSpans) {
    const trimmed = lineSpan.text.trim();
    if (!trimmed) continue;
    if (PROMPT_INJECTION_RE.test(trimmed)) continue;

    if (MUST_HEADING_RE.test(trimmed)) {
      sectionContext = 'MUST';
      continue;
    }
    if (PREFERRED_HEADING_RE.test(trimmed)) {
      sectionContext = 'PREFERRED';
      continue;
    }
    if (NEUTRAL_HEADING_RE.test(trimmed)) {
      sectionContext = null;
      continue;
    }

    const sentences = splitIntoSentences(originalText, lineSpan.start, lineSpan.end);
    for (const sentence of sentences) {
      if (!sentence.text.trim() || PROMPT_INJECTION_RE.test(sentence.text)) continue;
      const sentencePolarity = detectDirectCategory(sentence.text);
      const clauses = splitCompoundClauses(originalText, sentence);

      for (const clause of clauses) {
        if (!clause.text.trim() || PROMPT_INJECTION_RE.test(clause.text)) continue;

        const clauseHasJp = JAPANESE_MENTION_RE.test(clause.text);
        const matchedSkills = findTechSkills(clause.text);
        const jlptLevel = findJlptLevel(clause.text);

        let category = detectDirectCategory(clause.text) || sentencePolarity || sectionContext;
        const hasSignal =
          Boolean(category) ||
          matchedSkills.length > 0 ||
          clauseHasJp ||
          /(kinh\s+nghiệm|経験|年以上の|years?\s+of\s+experience)/i.test(clause.text);
        if (!hasSignal) continue;

        if (clauseHasJp) mentionsJapanese = true;
        if (!category) category = 'UNCLEAR';
        if (clauseHasJp && !jlptLevel && matchedSkills.length === 0) {
          category = 'UNCLEAR';
        }

        const skillCode = jlptLevel
          ? `JLPT_${jlptLevel}`
          : clauseHasJp && matchedSkills.length === 0
            ? 'JAPANESE_LEVEL'
            : matchedSkills[0]?.code || null;

        // Xác minh khớp từng ký tự với văn bản JD gốc
        if (originalText.slice(clause.start, clause.end) !== clause.text) {
          continue;
        }

        results.push({
          id: `demo-req-${results.length + 1}`,
          seq: results.length + 1,
          category,
          criterion: buildCriterionLabel(
            category,
            jlptLevel,
            clauseHasJp,
            matchedSkills,
            clause.text,
            ja
          ),
          quote: clause.text,
          startOffset: clause.start,
          endOffset: clause.end,
          skillCode,
          draft: true,
        });
      }
    }
  }

  if (results.length === 0) {
    for (const lineSpan of lineSpans) {
      const trimmed = trimSpan(originalText, lineSpan.start, lineSpan.end);
      if (trimmed && !PROMPT_INJECTION_RE.test(trimmed.text)) {
        results.push({
          id: 'demo-req-1',
          seq: 1,
          category: 'UNCLEAR',
          criterion: ja
            ? `要確認の記述：${abbreviate(trimmed.text, 140)}`
            : `Nội dung cần làm rõ: ${abbreviate(trimmed.text, 140)}`,
          quote: trimmed.text,
          startOffset: trimmed.start,
          endOffset: trimmed.end,
          skillCode: null,
          draft: true,
        });
        break;
      }
    }
  }

  if (!mentionsJapanese) {
    results.push({
      id: `demo-req-${results.length + 1}`,
      seq: results.length + 1,
      category: 'UNCLEAR',
      criterion: ja
        ? '日本語レベル：不明（JDにJLPT・日本語要件の記載なし）'
        : 'Mức tiếng Nhật: Chưa rõ (JD không đề cập yêu cầu JLPT hoặc tiếng Nhật)',
      quote: '',
      startOffset: null,
      endOffset: null,
      skillCode: 'JAPANESE_LEVEL',
      draft: true,
    });
  }

  return results;
}
