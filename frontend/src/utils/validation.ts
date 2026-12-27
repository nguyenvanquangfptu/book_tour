/**
 * Cùng mức chặt với @Email ở backend, thêm điều kiện phải có đuôi tên miền.
 * Không liệt kê đuôi được phép: danh sách cũ (com, vn, net...) chặn cả .dev,
 * .me, .co.uk trong khi trang đăng ký vẫn nhận chúng.
 */
export const isValidEmail = (email: string) => /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(email);
