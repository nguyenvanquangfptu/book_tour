import React from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { FaTimesCircle } from 'react-icons/fa';
import { useTranslation } from 'react-i18next';
import '../styles/checkout.css';

const PaymentCancel: React.FC = () => {
  const { t } = useTranslation();
  const navigate = useNavigate();

  return (
    <div className="container page">
      <div className="panel result result--fail">
        <FaTimesCircle aria-hidden="true" />
        <h1>{t('payment.cancelTitle')}</h1>
        <p>{t('payment.cancelText')}</p>
        <div className="btn-row">
          <button type="button" onClick={() => navigate('/tours')} className="btn btn-primary">{t('payment.exploreOthers')}</button>
          <Link to="/" className="btn btn-outline">{t('payment.home')}</Link>
        </div>
      </div>
    </div>
  );
};

export default PaymentCancel;
