import React, { useState } from 'react';
import { useLocation, useNavigate, Link } from 'react-router-dom';
import { FaChevronLeft, FaShieldAlt, FaCheckCircle } from 'react-icons/fa';
import Swal from 'sweetalert2';
import { formatPrice } from '../utils/formatPrice';
import { formatDate } from '../utils/formatDate';
import { isValidEmail } from '../utils/validation';
import { BookingService } from '../services/BookingService';
import { VoucherService } from '../services/VoucherService';
import { useCartStore } from '../store/useCartStore';
import { useTranslation } from 'react-i18next';
import '../styles/checkout.css';

interface LocationState {
  /** Có khi đi từ giỏ hàng, không có khi đặt thẳng từ trang chi tiết tour. */
  cartItemId?: number;
  tourId: number;
  tourTitle: string;
  guests: number;
  startDate: string;
  returnDate?: string;
  totalPrice: number;
}

const Checkout: React.FC = () => {
  const { t } = useTranslation();
  const location = useLocation();
  const navigate = useNavigate();
  const state = location.state as LocationState;
  const removeFromCart = useCartStore((s) => s.removeFromCart);

  const [formData, setFormData] = useState({
    fullName: '',
    email: '',
    phone: '',
    note: ''
  });
  const [loading, setLoading] = useState(false);
  
  // Voucher states
  const [voucherCode, setVoucherCode] = useState('');
  const [discountAmount, setDiscountAmount] = useState(0);
  const [voucherMessage, setVoucherMessage] = useState('');
  const [appliedVoucherCode, setAppliedVoucherCode] = useState('');

  // Nếu truy cập trực tiếp trang checkout mà không có data từ Tour Detail
  if (!state) {
    return (
      <div className="container page empty-state">
        <h2>{t('checkout.noTourInfoTitle')}</h2>
        <p>{t('checkout.noTourInfoDesc')}</p>
        <Link to="/tours" className="btn btn-primary">{t('checkout.viewTours')}</Link>
      </div>
    );
  }

  const handleInputChange = (e: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => {
    const { name, value } = e.target;
    setFormData(prev => ({ ...prev, [name]: value }));
  };

  const handleApplyVoucher = async () => {
    if (!voucherCode) return;
    try {
      setVoucherMessage('');
      const voucher = await VoucherService.getVoucherByCode(voucherCode);
      if (!voucher || !voucher.isActive) {
        setVoucherMessage(t('checkout.voucherInvalid'));
        setDiscountAmount(0);
        setAppliedVoucherCode('');
        return;
      }
      
      const now = new Date();
      if (voucher.validFrom && now < new Date(voucher.validFrom)) {
        setVoucherMessage(t('checkout.voucherNotStarted'));
        setDiscountAmount(0);
        setAppliedVoucherCode('');
        return;
      }
      if (voucher.validUntil && now > new Date(voucher.validUntil)) {
        setVoucherMessage(t('checkout.voucherExpired'));
        setDiscountAmount(0);
        setAppliedVoucherCode('');
        return;
      }
      if (voucher.usageLimit && voucher.usedCount >= voucher.usageLimit) {
        setVoucherMessage(t('checkout.voucherLimitReached'));
        setDiscountAmount(0);
        setAppliedVoucherCode('');
        return;
      }
      if (state.totalPrice < (voucher.minOrderValue || 0)) {
        setVoucherMessage(t('checkout.voucherMinOrder', { min: formatPrice(voucher.minOrderValue) }));
        setDiscountAmount(0);
        setAppliedVoucherCode('');
        return;
      }
      
      let discount = 0;
      if (voucher.discountAmount) {
        discount = voucher.discountAmount;
      } else if (voucher.discountPercentage) {
        // Làm tròn giống BookingServiceImpl, để số tiền ở đây đúng bằng số tiền bị thu.
        discount = Math.round(state.totalPrice * voucher.discountPercentage / 100);
        // maxDiscount > 0 mới là một mức trần; 0 hoặc bỏ trống nghĩa là không
        // chặn trần. Viết thẳng điều kiện thay vì dựa vào falsy của JavaScript,
        // để chỗ này khớp có chủ đích với backend chứ không phải tình cờ.
        if (voucher.maxDiscount > 0 && discount > voucher.maxDiscount) {
          discount = voucher.maxDiscount;
        }
      }
      
      setDiscountAmount(discount);
      setAppliedVoucherCode(voucher.code);
      setVoucherMessage(t('checkout.voucherSuccess'));
    } catch (error) {
      setVoucherMessage(t('checkout.voucherNotFound'));
      setDiscountAmount(0);
      setAppliedVoucherCode('');
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);

    try {
      // 1. Gửi request tạo Booking
      // Không gửi totalPrice và bookingDate: BookingRequest không có hai trường
      // đó, backend tự tính giá từ tour.price và tự đóng dấu thời gian. Gửi lên
      // chỉ khiến người đọc tưởng client đặt được giá.
      const bookingRequest: any = {
        tourId: state.tourId,
        travelDate: state.startDate,
        numberOfPeople: state.guests,
        customerName: formData.fullName,
        customerEmail: formData.email,
        customerPhone: formData.phone,
        note: formData.note
      };
      
      if (appliedVoucherCode) {
        bookingRequest.voucherCode = appliedVoucherCode;
      }

      const bookingResponse = await BookingService.createBooking(bookingRequest);
      
      const bookingData = bookingResponse?.data || bookingResponse;
      
      if (bookingData && bookingData.id) {
        // Đặt từ giỏ hàng thì món đó đã thành đơn: để lại trong giỏ là mời khách
        // bấm "Thanh toán" lần nữa và giữ chỗ gấp đôi. Bỏ khỏi giỏ hỏng cũng
        // không được làm hỏng thông báo đặt tour thành công.
        if (state.cartItemId) {
          removeFromCart(state.cartItemId).catch(() => {});
        }
        Swal.fire({
          icon: 'success',
          title: t('checkout.bookingSuccessTitle'),
          text: t('checkout.bookingSuccessText'),
          confirmButtonColor: 'var(--primary)'
        }).then(() => {
          navigate('/profile');
        });
      }
    } catch (error: any) {
      console.error('Checkout failed', error);
      // Backend nói rõ lý do: hết chỗ ngày nào, còn mấy chỗ, voucher sai ở đâu.
      // Nuốt hết rồi hiện một câu chung chung thì khách không biết phải sửa gì —
      // và không phân biệt được lỗi thử lại được (409) với lỗi phải đổi lựa chọn.
      const serverMessage = error.response?.data?.message;
      Swal.fire({
        icon: 'error',
        title: t('checkout.bookingErrorTitle'),
        text: serverMessage || t('checkout.bookingErrorText'),
        confirmButtonColor: 'var(--primary)'
      });
    } finally {
      setLoading(false);
    }
  };

  const isEmailInvalid = formData.email.length > 0 && !isValidEmail(formData.email);
  const isPhoneInvalid = formData.phone.length > 0 && !/^(0|\+84)[0-9]{9}$/.test(formData.phone);
  const isFormInvalid = isEmailInvalid || isPhoneInvalid;

  return (
    <div className="page page--tinted">
      <div className="container">
        <button type="button" onClick={() => navigate(-1)} className="flow-back">
          <FaChevronLeft aria-hidden="true" /> {t('checkout.back')}
        </button>
        <h1 className="flow-title">{t('checkout.secureCheckout')}</h1>

        <div className="flow-grid">
          {/* Form Thông Tin */}
          <div className="panel">
            <h2 className="panel-title">{t('checkout.contactInfo')}</h2>
            <form onSubmit={handleSubmit} id="checkout-form" autoComplete="off">
              <div className="input-group">
                <label className="input-label">{t('checkout.fullName')}</label>
                <input
                  type="text"
                  name="fullName"
                  className="input-field"
                  placeholder={t('checkout.fullNamePlaceholder')}
                  value={formData.fullName}
                  onChange={handleInputChange}
                  autoComplete="off"
                  required
                />
              </div>

              <div className="form-row">
                <div className="input-group">
                  <label className="input-label">{t('checkout.email')}</label>
                  <input
                    type="email"
                    name="email"
                    className="input-field"
                    placeholder={t('checkout.emailPlaceholder')}
                    value={formData.email}
                    onChange={handleInputChange}
                    autoComplete="off"
                    required
                  />
                  {isEmailInvalid && <span className="field-error">{t('checkout.emailInvalid')}</span>}
                </div>

                <div className="input-group">
                  <label className="input-label">{t('checkout.phone')}</label>
                  <input
                    type="tel"
                    name="phone"
                    className="input-field"
                    placeholder={t('checkout.phonePlaceholder')}
                    value={formData.phone}
                    onChange={handleInputChange}
                    autoComplete="off"
                    required
                  />
                  {isPhoneInvalid && <span className="field-error">{t('checkout.phoneInvalid')}</span>}
                </div>
              </div>

              <div className="input-group">
                <label className="input-label">{t('checkout.note')}</label>
                <textarea
                  name="note"
                  className="input-field"
                  rows={4}
                  placeholder={t('checkout.notePlaceholder')}
                  value={formData.note}
                  onChange={handleInputChange}
                ></textarea>
              </div>
            </form>

            <p className="security-notice">
              <FaShieldAlt aria-hidden="true" /> {t('checkout.securityNotice')}
            </p>
          </div>

          {/* Tóm tắt Booking */}
          <aside className="panel flow-aside">
            <h2 className="panel-title">{t('checkout.tripSummary')}</h2>

            <div className="summary-tour">
              <h3>{state.tourTitle}</h3>
              <p><span>{t('checkout.departureDate')}</span><strong>{formatDate(state.startDate)}</strong></p>
              {state.returnDate && <p><span>{t('checkout.returnDate')}</span><strong>{formatDate(state.returnDate)}</strong></p>}
              <p><span>{t('checkout.guests')}</span><strong>{state.guests} {t('checkout.guestsCount')}</strong></p>
            </div>

            <div className="voucher">
              <div className="voucher__row">
                <input
                  type="text"
                  className="input-field"
                  placeholder={t('checkout.voucherPlaceholder')}
                  value={voucherCode}
                  onChange={(e) => setVoucherCode(e.target.value)}
                />
                <button type="button" className="btn btn-outline" onClick={handleApplyVoucher}>
                  {t('checkout.apply')}
                </button>
              </div>
              {voucherMessage && (
                <p className={`voucher__message ${discountAmount > 0 ? 'is-ok' : ''}`}>{voucherMessage}</p>
              )}
            </div>

            <div className="price-row">
              <span>{t('checkout.ticketPrice', { guests: state.guests })}</span>
              <span>{formatPrice(state.totalPrice)}</span>
            </div>
            <div className="price-row">
              <span>{t('checkout.taxAndFee')}</span>
              <span>0 VNĐ</span>
            </div>
            {discountAmount > 0 && (
              <div className="price-row is-discount">
                <span>{t('checkout.discount')}</span>
                <span>-{formatPrice(discountAmount)}</span>
              </div>
            )}
            <div className="price-row total">
              <span>{t('checkout.totalPayment')}</span>
              <span className="total-amount">{formatPrice(Math.max(0, Math.round(state.totalPrice - discountAmount)))}</span>
            </div>

            <button type="submit" form="checkout-form" className="btn btn-cta btn-block" disabled={loading || isFormInvalid}>
              {loading ? t('checkout.processing') : (
                <>
                  <FaCheckCircle aria-hidden="true" /> {t('checkout.confirmBooking')}
                </>
              )}
            </button>
            <p className="flow-note">{t('checkout.adminNotice')}</p>
          </aside>
        </div>
      </div>
    </div>
  );
};

export default Checkout;
