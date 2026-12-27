import React from 'react';
import { useTranslation } from 'react-i18next';
import { FaCheckCircle } from 'react-icons/fa';
import LegalPage from '../components/LegalPage';

const RefundPolicyPage: React.FC = () => {
  const { t } = useTranslation();

  return (
    <LegalPage title={t('profile.refund.title')} subtitle={t('profile.refund.subtitle')}>
      <article className="panel legal">
        <p>{t('profile.refund.intro')}</p>

        <h2>{t('profile.refund.h1')}</h2>
        <ul>
          <li><FaCheckCircle className="is-ok" aria-hidden="true" /> {t('profile.refund.li1')}</li>
          <li><FaCheckCircle className="is-warn" aria-hidden="true" /> {t('profile.refund.li2')}</li>
          <li><FaCheckCircle className="is-bad" aria-hidden="true" /> {t('profile.refund.li3')}</li>
        </ul>

        <h2>{t('profile.refund.h2')}</h2>
        <p>{t('profile.refund.p2')}</p>

        <h2>{t('profile.refund.h3')}</h2>
        <p>{t('profile.refund.p3')}</p>
      </article>
    </LegalPage>
  );
};

export default RefundPolicyPage;
