import React, { useEffect, useRef, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import axios from 'axios';
import { FaExclamationTriangle, FaSpinner } from 'react-icons/fa';
import { useTranslation } from 'react-i18next';
import { BookingService } from '../services/BookingService';
import '../styles/checkout.css';

/** Nút "Thanh toán ngay" trong email duyệt đơn dẫn tới đây: tạo link PayOS rồi chuyển khách sang đó. */
const PaymentRedirect: React.FC = () => {
  const { t } = useTranslation();
  const { bookingId = '' } = useParams();
  const isValidId = /^[1-9]\d*$/.test(bookingId);
  const [error, setError] = useState('');
  // StrictMode chạy effect hai lần khi dev. Mỗi lần tạo link mới thì link cũ bị
  // hủy, nên gọi hai lần là chuyển khách tới một link đã chết.
  const requestedId = useRef('');

  useEffect(() => {
    if (!isValidId || requestedId.current === bookingId) return;
    requestedId.current = bookingId;

    BookingService.createPayOSUrl(Number(bookingId))
      .then(url => {
        if (!/^https?:\/\//.test(url)) throw new Error('Máy chủ không trả về link thanh toán');
        // replace chứ không gán href: để trang này lại trong lịch sử thì khách
        // bấm Back từ PayOS sẽ rơi vào đây và bị đẩy sang PayOS lần nữa.
        window.location.replace(url);
      })
      .catch(err => {
        console.error('Lỗi tạo link thanh toán:', err);
        const response = axios.isAxiosError(err) ? err.response : undefined;
        setError(response?.status === 404
          ? t('payment.invalidBooking')
          : response?.data?.message || t('payment.redirectError'));
      });
  }, [bookingId, isValidId, t]);

  const message = isValidId ? error : t('payment.invalidBooking');

  if (!message) {
    return (
      <div className="container page">
        <div className="panel result result--ok" role="status">
          <FaSpinner className="fa-spin" aria-hidden="true" />
          <p>{t('payment.redirecting')}</p>
        </div>
      </div>
    );
  }

  return (
    <div className="container page">
      <div className="panel result result--warn" role="alert">
        <FaExclamationTriangle aria-hidden="true" />
        <h1>{t('payment.redirectErrorTitle')}</h1>
        <p>{message}</p>
        <div className="btn-row">
          <Link to="/profile" state={{ tab: 'bookings' }} className="btn btn-primary">{t('payment.viewBooking')}</Link>
          <Link to="/" className="btn btn-outline">{t('payment.home')}</Link>
        </div>
      </div>
    </div>
  );
};

export default PaymentRedirect;
