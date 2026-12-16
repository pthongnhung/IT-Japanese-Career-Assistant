/**
 * Tập trung khóa dịch giao diện (uiLang) cho T003B theo SRS Chương 12.
 * Quy ước:
 * - Mỗi thời điểm chỉ hiển thị 1 ngôn ngữ giao diện (vi hoặc ja).
 * - Không dịch tên trường hoặc giá trị JSON gốc trả về từ API.
 */
export const TRANSLATIONS = {
  vi: {
    locale: 'vi-VN',
    documentTitle: 'IT Japanese Career Assistant · Kiểm tra kết nối',
    brandShort: 'IJCA',
    brandName: 'IT Japanese Career Assistant',
    languageGroupLabel: 'Chọn ngôn ngữ giao diện',
    pageTitle: 'Kiểm tra kết nối',
    pageSubtitle: 'Kiểm tra kết nối giữa giao diện, Backend API và cơ sở dữ liệu PostgreSQL.',
    recheckButton: 'Kiểm tra lại kết nối',
    checkingButton: 'Đang kiểm tra…',
    lastCheckedLabel: 'Lần kiểm tra gần nhất',
    noTimestamp: 'Chưa có dữ liệu',
    overall: {
      loading: 'Đang kiểm tra kết nối tới các thành phần hệ thống…',
      healthy: 'Hệ thống đang hoạt động bình thường · 3/3 thành phần đã kết nối',
      degraded: 'Phát hiện sự cố kết nối cơ sở dữ liệu · 2/3 thành phần khả dụng',
      error: 'Không thể kết nối tới Backend API · 1/3 thành phần khả dụng',
      nodata: 'Chưa có dữ liệu kiểm tra hệ thống',
    },
    errorBannerTitle: 'Phát hiện sự cố kết nối',
    errorBackendHint: 'Không thể kết nối tới Backend API. Hãy kiểm tra Spring Boot đang chạy và thử lại.',
    errorDatabaseHint: 'Backend API đã phản hồi nhưng không thể truy vấn PostgreSQL. Hãy kiểm tra container Docker PostgreSQL và thử lại.',
    sectionStatusTitle: 'Trạng thái kết nối',
    status: {
      connected: 'Đã kết nối',
      loading: 'Đang kiểm tra…',
      warning: 'Suy giảm',
      error: 'Không thể kết nối',
      nodata: 'Chưa có dữ liệu',
    },
    services: {
      frontendName: 'Frontend',
      frontendStack: 'ReactJS · Vite · Tailwind CSS',
      backendName: 'Backend API',
      backendStack: 'Spring Boot',
      databaseName: 'PostgreSQL Database',
      databaseEngineFallback: 'PostgreSQL',
      querySuccess: 'SELECT 1 thành công',
      queryFailed: 'Truy vấn SELECT 1 thất bại',
      noDataDetail: 'Chưa có dữ liệu',
      networkError: 'Không thể kết nối tới máy chủ Backend',
      actuatorLabel: 'Actuator Health',
      httpLabel: 'HTTP',
    },
    apiSection: {
      title: 'Phản hồi JSON từ API',
      expand: 'Mở xem chi tiết',
      collapse: 'Thu gọn',
      copy: 'Sao chép',
      copied: 'Đã sao chép',
      noData: 'Chưa có dữ liệu phản hồi.',
    },
  },
  ja: {
    locale: 'ja-JP',
    documentTitle: 'IT Japanese Career Assistant · 接続確認',
    brandShort: 'IJCA',
    brandName: 'IT Japanese Career Assistant',
    languageGroupLabel: '表示言語を選択',
    pageTitle: '接続確認',
    pageSubtitle: 'フロントエンド、Backend API、PostgreSQL データベースの接続状態を確認します。',
    recheckButton: '接続を再確認',
    checkingButton: '確認中…',
    lastCheckedLabel: '最終確認日時',
    noTimestamp: 'データなし',
    overall: {
      loading: '各コンポーネントへの接続状態を確認しています…',
      healthy: 'システムは正常に稼働しています · 3/3 コンポーネント接続済み',
      degraded: 'データベース接続に問題があります · 2/3 コンポーネント利用可能',
      error: 'Backend API に接続できません · 1/3 コンポーネント利用可能',
      nodata: '接続確認データがまだありません',
    },
    errorBannerTitle: '接続エラーを検出しました',
    errorBackendHint: 'Backend API に接続できません。Spring Boot が起動しているか確認して再試行してください。',
    errorDatabaseHint: 'Backend API は応答していますが、PostgreSQL に接続できません。Docker の PostgreSQL コンテナを確認して再試行してください。',
    sectionStatusTitle: '接続状態',
    status: {
      connected: '接続済み',
      loading: '確認中…',
      warning: '一部障害',
      error: '接続できません',
      nodata: 'データなし',
    },
    services: {
      frontendName: 'Frontend',
      frontendStack: 'ReactJS · Vite · Tailwind CSS',
      backendName: 'Backend API',
      backendStack: 'Spring Boot',
      databaseName: 'データベース',
      databaseEngineFallback: 'PostgreSQL',
      querySuccess: 'SELECT 1 正常',
      queryFailed: 'SELECT 1 失敗',
      noDataDetail: 'データなし',
      networkError: 'Backend サーバーに接続できません',
      actuatorLabel: 'Actuator Health',
      httpLabel: 'HTTP',
    },
    apiSection: {
      title: 'API レスポンス詳細',
      expand: '詳細を表示',
      collapse: '折りたたむ',
      copy: 'コピー',
      copied: 'コピーしました',
      noData: 'レスポンスデータがありません。',
    },
  },
};

export function formatCheckedTimestamp(isoString, lang) {
  if (!isoString) {
    return TRANSLATIONS[lang]?.noTimestamp || TRANSLATIONS.vi.noTimestamp;
  }
  const date = new Date(isoString);
  if (Number.isNaN(date.getTime())) {
    return isoString;
  }
  const locale = TRANSLATIONS[lang]?.locale || 'vi-VN';
  return new Intl.DateTimeFormat(locale, {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false,
  }).format(date);
}
