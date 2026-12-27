/**
 * '2027-01-10' -> '10/01/2027'. Tách chuỗi chứ không qua new Date(): Date hiểu
 * ngày không kèm giờ là nửa đêm UTC, ở múi giờ âm sẽ hiện lùi một ngày.
 */
export const formatDate = (isoDate: string | undefined | null) =>
  isoDate ? isoDate.slice(0, 10).split('-').reverse().join('/') : '';

/**
 * '2026-12-25T06:40:12' -> '13:40 25/12/2026'. Máy chủ gửi giờ UTC nhưng không
 * kèm múi giờ; để nguyên thì trình duyệt hiểu là giờ máy và hiện sớm 7 tiếng.
 */
export const formatDateTime = (utcDateTime: string) =>
  new Date(/(Z|[+-]\d\d:\d\d)$/.test(utcDateTime) ? utcDateTime : `${utcDateTime}Z`).toLocaleString('vi-VN', {
    timeZone: 'Asia/Ho_Chi_Minh', hour: '2-digit', minute: '2-digit', day: '2-digit', month: '2-digit', year: 'numeric',
  });

/** '10/01/2027 → 12/01/2027'. Tour trong ngày chỉ hiện một ngày. */
export const formatTrip = (departureDate: string, returnDate?: string | null) =>
  returnDate && returnDate !== departureDate
    ? `${formatDate(departureDate)} → ${formatDate(returnDate)}`
    : formatDate(departureDate);
