import React from 'react';
import { useTranslation } from 'react-i18next';
import { FaCheckCircle } from 'react-icons/fa';
import LegalPage from '../components/LegalPage';

const PrivacyPolicyPage: React.FC = () => {
  const { t } = useTranslation();

  return (
    <LegalPage title={t('profile.privacy.title')} subtitle={t('profile.privacy.subtitle')}>
      <article className="panel legal">
        <p>{t('profile.privacy.intro')}</p>

        <h2>{t('profile.privacy.h1')}</h2>
        <p>{t('profile.privacy.p1')}</p>

        <h2>{t('profile.privacy.h2')}</h2>
        <p>{t('profile.privacy.p2')}</p>
        <ul>
          {[1, 2, 3, 4].map((n) => (
            <li key={n}><FaCheckCircle className="is-ok" aria-hidden="true" /> {t(`profile.privacy.li${n}`)}</li>
          ))}
        </ul>
      </article>
    </LegalPage>
  );
};

export default PrivacyPolicyPage;
