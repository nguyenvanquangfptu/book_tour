/**
 * Giá trong database đã được bỏ 3 số 0 so với giá gốc (2.500.000 → 2.500), và
 * con số đó chính là số tiền hiển thị lẫn số tiền PayOS thu. Đừng nhân lại 1000
 * ở bất kỳ đâu: khách sẽ thấy một giá và bị thu một giá khác.
 */
export const formatPrice = (price: number | undefined | null) => {
  if (price === undefined || price === null) return '0 VNĐ';
  return price.toLocaleString('vi-VN') + ' VNĐ';
};
