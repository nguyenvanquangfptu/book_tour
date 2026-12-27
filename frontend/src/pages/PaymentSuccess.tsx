import React, { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { FaCheckCircle, FaExclamationTriangle, FaSpinner } from 'react-icons/fa';
import api from '../api/axiosConfig';
import { useTranslation } from 'react-i18next';
import '../styles/checkout.css';

const PaymentSuccess: React.FC = () => {
  const { t } = useTranslation();
  const [searchParams] = useSearchParams();
  const [isVerifying, setIsVerifying] = useState(true);
  const [verificationError, setVerificationError] = useState<string | null>(null);

  useEffect(() => {
    const orderCode = searchParams.get('orderCode');
    const status = searchParams.get('status');

    if (orderCode && status === 'PAID') {
      // Verify with backend
      api.get('/payment/payos_transfer_handler/verify', { params: { orderCode } })
        .then((response: any) => {
          if (response.success === "true" || response.status === "PAID") {
            setIsVerifying(false);
          } else {
            setIsVerifying(false);
            setVerificationError(t('payment.verifyFail'));
          }
        })
        .catch((error) => {
          console.error("Lỗi xác thực:", error);
          setIsVerifying(false);
          setVerificationError(t('payment.verifyError'));
        });
    } else {
      setIsVerifying(false);
      setVerificationError(t('payment.verifyFail'));
    }
  }, [searchParams]);

  if (isVerifying) {
    return (
      <div className="container page">
        <div className="panel result result--ok">
          <FaSpinner className="fa-spin" aria-hidden="true" />
          <p>{t('payment.verifying')}</p>
        </div>
      </div>
    );
  }

  // Chỉ báo thành công khi server đã xác nhận đúng giao dịch này.
  const confirmed = !verificationError;

  return (
    <div className="container page">
      <div className={`panel result ${confirmed ? 'result--ok' : 'result--warn'}`}>
        {confirmed ? <FaCheckCircle aria-hidden="true" /> : <FaExclamationTriangle aria-hidden="true" />}
        <h1>{t(confirmed ? 'payment.successTitle' : 'payment.unconfirmedTitle')}</h1>
        <p>{verificationError || t('payment.successText')}</p>
        <div className="btn-row">
          <Link to="/profile" state={{ tab: 'bookings' }} className="btn btn-primary">{t('payment.viewBooking')}</Link>
          <Link to="/" className="btn btn-outline">{t('payment.home')}</Link>
        </div>
      </div>
    </div>
  );
};

export default PaymentSuccess;
