/**
 * '2027-01-10' -> '10/01/2027'. Tách chuỗi chứ không qua new Date(): Date hiểu
 * ngày không kèm giờ là nửa đêm UTC, ở múi giờ âm sẽ hiện lùi một ngày.
 */
export const formatDate = (isoDate: string | undefined | null) =>
  isoDate ? isoDate.slice(0, 10).split('-').reverse().join('/') : '';

/** '10/01/2027 → 12/01/2027'. Tour trong ngày chỉ hiện một ngày. */
export const formatTrip = (departureDate: string, returnDate?: string | null) =>
  returnDate && returnDate !== departureDate
    ? `${formatDate(departureDate)} → ${formatDate(returnDate)}`
    : formatDate(departureDate);
