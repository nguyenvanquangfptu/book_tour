import React, { useState, useMemo } from 'react';
import { FaDownload, FaStar } from 'react-icons/fa';
import { formatPrice } from '../../utils/formatPrice';
import { formatDateOnly } from '../../utils/formatDate';
import { BookingService } from '../../services/BookingService';
import api from '../../api/axiosConfig';
import { useQueryClient } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import Swal from 'sweetalert2';

interface BookingHistoryTabProps {
  bookings: any[];
  setSelectedBooking: (booking: any) => void;
  triggerPrint: (booking: any) => void;
  isGeneratingPDF: boolean;
  setMessage: (msg: { text: string; type: string }) => void;
}

const BookingHistoryTab: React.FC<BookingHistoryTabProps> = ({ 
  bookings, 
  setSelectedBooking, 
  triggerPrint, 
  isGeneratingPDF,
  setMessage
}) => {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const [showReviewForm, setShowReviewForm] = useState<number | null>(null);
  const [reviewData, setReviewData] = useState({ rating: 5, comment: '' });
  const [loading, setLoading] = useState(false);

  // Filter and Sort states
  const [filterStatus, setFilterStatus] = useState<string>('ALL');
  const [filterTravelDate, setFilterTravelDate] = useState<string>('');
  const [sortBy, setSortBy] = useState<string>('bookingDate_desc');

  const processedBookings = useMemo(() => {
    let result = [...bookings];

    if (filterStatus !== 'ALL') {
      result = result.filter(b => b.status === filterStatus);
    }

    if (filterTravelDate) {
      result = result.filter(b => {
        if (!b.travelDate) return false;
        // Compare just the YYYY-MM-DD part
        const bDate = new Date(b.travelDate);
        // Adjust for local timezone if necessary, or just use substring if it's an ISO string
        // Usually, travelDate is like "2026-06-25T00:00:00.000Z"
        const formattedDate = bDate.toISOString().split('T')[0];
        return formattedDate === filterTravelDate;
      });
    }

    result.sort((a, b) => {
      if (sortBy === 'price_desc') return b.totalPrice - a.totalPrice;
      if (sortBy === 'price_asc') return a.totalPrice - b.totalPrice;
      if (sortBy === 'bookingDate_asc') return new Date(a.bookingDate).getTime() - new Date(b.bookingDate).getTime();
      return new Date(b.bookingDate).getTime() - new Date(a.bookingDate).getTime();
    });

    return result;
  }, [bookings, filterStatus, filterTravelDate, sortBy]);

  const handleReviewSubmit = async (booking: any) => {
    try {
      setLoading(true);
      if (booking.reviewed) {
        await api.put(`/reviews/${booking.reviewId}`, { tourId: booking.tourId, rating: reviewData.rating, comment: reviewData.comment });
        setMessage({ text: t('profile.bookingHistory.reviewSuccess'), type: 'success' });
      } else {
        await api.post('/reviews', { tourId: booking.tourId, rating: reviewData.rating, comment: reviewData.comment });
        setMessage({ text: t('profile.bookingHistory.reviewThanks'), type: 'success' });
      }
      setShowReviewForm(null);
      queryClient.invalidateQueries({ queryKey: ['bookings'] });
    } catch(e: any) {
      setMessage({ text: e.response?.data?.message || t('profile.bookingHistory.reviewFailed'), type: 'error' });
    } finally {
      setLoading(false);
      window.scrollTo({ top: 0, behavior: 'smooth' });
    }
  };

  const handlePayment = async (bookingId: number) => {
    try {
      const res = await BookingService.createPayOSUrl(bookingId);
      const paymentData = res?.data || res;
      const url = typeof paymentData === 'string' ? paymentData : paymentData?.paymentUrl;
      if (url) {
        window.location.href = url;
      } else {
        Swal.fire('Lỗi', t('profile.bookingHistory.paymentUrlError'), 'error');
      }
    } catch(e: any) {
      console.error('Lỗi tạo link thanh toán:', e);
      const errorMsg = e.response?.data?.message || t('profile.bookingHistory.paymentCreateError');
      Swal.fire('Lỗi', errorMsg, 'error');
    }
  };

  // Backend đã có PUT /api/bookings/{id}/cancel và BookingService.cancelBooking
  // từ lâu, bộ khóa dịch cũng đã đủ (cancelConfirmTitle, yesCancel, noKeep...) -
  // chỉ thiếu đúng nút bấm, nên khách không có cách nào tự hủy đơn.
  const handleCancelBooking = async (bookingId: number) => {
    const confirmation = await Swal.fire({
      icon: 'warning',
      title: t('profile.bookingHistory.cancelConfirmTitle'),
      text: t('profile.bookingHistory.cancelConfirmText'),
      showCancelButton: true,
      confirmButtonText: t('profile.bookingHistory.yesCancel'),
      cancelButtonText: t('profile.bookingHistory.noKeep'),
      confirmButtonColor: '#ef4444',
      cancelButtonColor: '#64748b'
    });
    if (!confirmation.isConfirmed) return;

    try {
      await BookingService.cancelBooking(bookingId);
      queryClient.invalidateQueries({ queryKey: ['bookings'] });
      Swal.fire(
        t('profile.bookingHistory.cancelSuccessTitle'),
        t('profile.bookingHistory.cancelSuccessText'),
        'success'
      );
    } catch(e: any) {
      // Server nói rõ lý do: đơn đã thanh toán thì phải liên hệ hỗ trợ, tour đã
      // khởi hành thì không hủy được nữa.
      Swal.fire(
        t('profile.bookingHistory.cancelErrorTitle'),
        e.response?.data?.message || t('profile.bookingHistory.cancelErrorText'),
        'error'
      );
    }
  };

  const statusLabel = (status: string) =>
    status === 'PENDING' ? t('profile.bookingHistory.statusPending')
      : status === 'CONFIRMED' ? t('profile.bookingHistory.statusApproved')
        : status === 'PAID' ? t('profile.bookingHistory.statusPaid')
          : t('profile.bookingHistory.statusCancelled');

  return (
    <div>
      <h2 className="panel-title">{t('profile.bookingHistory.title')}</h2>

      <div className="booking-filters">
        <div className="input-group">
          <label className="input-label">{t('profile.bookingHistory.filterStatus', 'Trạng thái')}</label>
          <select className="input-field" value={filterStatus} onChange={e => setFilterStatus(e.target.value)}>
            <option value="ALL">{t('profile.bookingHistory.all', 'Tất cả')}</option>
            <option value="PENDING">{t('profile.bookingHistory.statusPending', 'Chờ thanh toán')}</option>
            <option value="CONFIRMED">{t('profile.bookingHistory.statusApproved', 'Đã xác nhận')}</option>
            <option value="PAID">{t('profile.bookingHistory.statusPaid', 'Đã thanh toán')}</option>
            <option value="CANCELLED">{t('profile.bookingHistory.statusCancelled', 'Đã hủy')}</option>
          </select>
        </div>

        <div className="input-group">
          <label className="input-label">{t('profile.bookingHistory.filterTravelDate', 'Ngày đi')}</label>
          <input className="input-field" type="date" value={filterTravelDate} onChange={e => setFilterTravelDate(e.target.value)} />
        </div>

        <div className="input-group">
          <label className="input-label">{t('profile.bookingHistory.sortBy', 'Sắp xếp theo')}</label>
          <select className="input-field" value={sortBy} onChange={e => setSortBy(e.target.value)}>
            <option value="bookingDate_desc">{t('profile.bookingHistory.sortNewest', 'Ngày đặt (Mới nhất)')}</option>
            <option value="bookingDate_asc">{t('profile.bookingHistory.sortOldest', 'Ngày đặt (Cũ nhất)')}</option>
            <option value="price_asc">{t('profile.bookingHistory.sortPriceAsc', 'Giá (Thấp đến cao)')}</option>
            <option value="price_desc">{t('profile.bookingHistory.sortPriceDesc', 'Giá (Cao đến thấp)')}</option>
          </select>
        </div>
      </div>

      {processedBookings.length === 0 ? (
        <p className="profile-hint">{t('profile.bookingHistory.noBookings')}</p>
      ) : (
        <div className="booking-list">
          {processedBookings.map((booking, idx) => (
            <div key={idx} className="booking-row">
              <div>
                <h3>{t('profile.bookingHistory.bookingCode')}{booking.id}</h3>
                <p>{t('profile.bookingHistory.date')}: {formatDateOnly(booking.bookingDate)}</p>
                <p>{t('profile.bookingHistory.quantity')}: {booking.numberOfPeople} {t('profile.bookingHistory.people')}</p>
                <p>{t('profile.bookingHistory.totalAmount')}: <strong>{formatPrice(booking.totalPrice)}</strong></p>
              </div>
              <div className="booking-row__side">
                <span className={`status status--${booking.status}`}>{statusLabel(booking.status)}</span>
                <div className="booking-row__actions">
                  <button type="button" className="btn btn-secondary btn-sm" onClick={() => setSelectedBooking(booking)}>
                    {t('profile.bookingHistory.viewDetails')}
                  </button>
                  {/* Chỉ hai trạng thái này khách mới tự hủy được: đơn đã thanh
                      toán phải qua bộ phận hỗ trợ để hoàn tiền (backend chặn). */}
                  {(booking.status === 'PENDING' || booking.status === 'CONFIRMED') && (
                    <button type="button" className="btn btn-danger btn-sm" onClick={() => handleCancelBooking(booking.id)}>
                      {t('profile.bookingHistory.cancelBooking')}
                    </button>
                  )}
                  {booking.status === 'CONFIRMED' && (
                    <button type="button" className="btn btn-cta btn-sm" onClick={() => handlePayment(booking.id)}>
                      {t('profile.bookingHistory.payNow')}
                    </button>
                  )}
                  {booking.status === 'PAID' && (
                    <>
                      <button
                        type="button"
                        className="btn btn-secondary btn-sm"
                        onClick={() => {
                          setShowReviewForm(booking.id);
                          setReviewData({
                            rating: booking.reviewed ? booking.reviewRating : 5,
                            comment: booking.reviewed ? booking.reviewComment : ''
                          });
                        }}
                      >
                        {booking.reviewed ? t('profile.bookingHistory.editReview') : t('profile.bookingHistory.reviewTour')}
                      </button>
                      <button type="button" className="btn btn-primary btn-sm" onClick={() => triggerPrint(booking)} disabled={isGeneratingPDF}>
                        <FaDownload /> {isGeneratingPDF ? t('profile.bookingHistory.downloading') : t('profile.bookingHistory.downloadE_Ticket')}
                      </button>
                    </>
                  )}
                </div>
              </div>

              {/* Review Inline Form */}
              {showReviewForm === booking.id && (
                <div className="booking-review">
                  <h4>{t('profile.bookingHistory.reviewTitle')}{booking.tourTitle}</h4>
                  <div className="booking-review__stars">
                    {[1, 2, 3, 4, 5].map(star => (
                      <button key={star} type="button" aria-label={`${star}/5`} className={star <= reviewData.rating ? 'is-on' : ''} onClick={() => setReviewData({ ...reviewData, rating: star })}>
                        <FaStar />
                      </button>
                    ))}
                  </div>
                  <textarea
                    className="input-field"
                    placeholder={t('profile.bookingHistory.reviewPlaceholder')}
                    value={reviewData.comment}
                    onChange={e => setReviewData({ ...reviewData, comment: e.target.value })}
                  />
                  <div className="booking-row__actions">
                    <button type="button" className="btn btn-secondary btn-sm" onClick={() => setShowReviewForm(null)}>
                      {t('profile.bookingHistory.cancel')}
                    </button>
                    <button type="button" className="btn btn-primary btn-sm" onClick={() => handleReviewSubmit(booking)} disabled={loading}>
                      {loading ? t('profile.bookingHistory.saving') : t('profile.bookingHistory.submitBtn')}
                    </button>
                  </div>
                </div>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  );
};

export default BookingHistoryTab;
