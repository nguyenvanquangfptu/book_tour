import React from 'react';
import { useTranslation } from 'react-i18next';
import LegalPage from '../components/LegalPage';

const FAQPage: React.FC = () => {
  const { t } = useTranslation();

  return (
    <LegalPage title={t('profile.faq.title')} subtitle={t('profile.faq.subtitle')}>
      <div className="faq">
        {[1, 2, 3].map((n) => (
          <details key={n} className="panel" open={n === 1}>
            <summary>{t(`profile.faq.q${n}`)}</summary>
            <p>{t(`profile.faq.a${n}`)}</p>
          </details>
        ))}
      </div>
    </LegalPage>
  );
};

export default FAQPage;
