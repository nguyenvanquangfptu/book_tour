/**
 * '2027-01-10' -> '10/01/2027'. Tách chuỗi chứ không qua new Date(): Date hiểu
 * ngày không kèm giờ là nửa đêm UTC, ở múi giờ âm sẽ hiện lùi một ngày.
 */
export const formatDate = (isoDate: string | undefined | null) =>
  isoDate ? isoDate.slice(0, 10).split('-').reverse().join('/') : '';

/**
 * Máy chủ gửi giờ UTC nhưng không kèm múi giờ; để nguyên thì trình duyệt hiểu là
 * giờ máy và hiện sớm 7 tiếng.
 */
const parseUtc = (utcDateTime: string) =>
  new Date(/(Z|[+-]\d\d:\d\d)$/.test(utcDateTime) ? utcDateTime : `${utcDateTime}Z`);

const VIETNAM_DATE = { timeZone: 'Asia/Ho_Chi_Minh', day: '2-digit', month: '2-digit', year: 'numeric' } as const;

/** '2026-12-25T06:40:12' -> '13:40 25/12/2026' */
export const formatDateTime = (utcDateTime: string) =>
  parseUtc(utcDateTime).toLocaleString('vi-VN', { ...VIETNAM_DATE, hour: '2-digit', minute: '2-digit' });

/** Chỉ lấy ngày: '2026-12-25T18:00:00' -> '26/12/2026' vì lúc đó ở Việt Nam đã sang ngày mới. */
export const formatDateOnly = (utcDateTime: string) =>
  parseUtc(utcDateTime).toLocaleDateString('vi-VN', VIETNAM_DATE);

/** '10/01/2027 → 12/01/2027'. Tour trong ngày chỉ hiện một ngày. */
export const formatTrip = (departureDate: string, returnDate?: string | null) =>
  returnDate && returnDate !== departureDate
    ? `${formatDate(departureDate)} → ${formatDate(returnDate)}`
    : formatDate(departureDate);
