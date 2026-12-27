import React from 'react';
import { FaFileInvoiceDollar, FaDownload } from 'react-icons/fa';
import { formatPrice } from '../../utils/formatPrice';
import { formatDateOnly } from '../../utils/formatDate';
import { useTranslation } from 'react-i18next';

interface BillingTabProps {
  bookings: any[];
  triggerPrint: (booking: any) => void;
  isGeneratingPDF: boolean;
  setSelectedBooking: (booking: any) => void;
}

const BillingTab: React.FC<BillingTabProps> = ({ bookings, triggerPrint, isGeneratingPDF, setSelectedBooking }) => {
  const { t } = useTranslation();
  const paidBookings = bookings.filter(b => b.status === 'PAID');

  return (
    <div>
      <h2 className="panel-title">{t('profile.billing.title')}</h2>
      {paidBookings.length === 0 ? (
        <div className="empty-state">
          <FaFileInvoiceDollar />
          <p>{t('profile.billing.noTransactions')}</p>
        </div>
      ) : (
        <div className="booking-list">
          {paidBookings.map((booking, idx) => (
            <div key={idx} className="booking-row">
              <div>
                <h3>{t('profile.billing.transactionId')} #{booking.id}</h3>
                <p>{t('profile.billing.date')}: {formatDateOnly(booking.bookingDate)}</p>
                <p><strong>{formatPrice(booking.totalPrice)}</strong></p>
              </div>
              <div className="booking-row__side">
                <span className="status status--PAID">{t('profile.billing.statusPaid')}</span>
                <div className="booking-row__actions">
                  <button type="button" className="btn btn-secondary btn-sm" onClick={() => setSelectedBooking(booking)}>
                    {t('profile.bookingHistory.viewDetails')}
                  </button>
                  <button type="button" className="btn btn-primary btn-sm" onClick={() => triggerPrint(booking)} disabled={isGeneratingPDF}>
                    <FaDownload /> {isGeneratingPDF ? t('profile.bookingHistory.generatingTicket') : t('profile.billing.downloadE_Ticket')}
                  </button>
                </div>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};

export default BillingTab;
