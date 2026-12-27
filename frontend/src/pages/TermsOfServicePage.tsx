import React from 'react';
import { useTranslation } from 'react-i18next';
import LegalPage from '../components/LegalPage';

const TermsOfServicePage: React.FC = () => {
  const { t } = useTranslation();

  return (
    <LegalPage title={t('profile.terms.title')} subtitle={t('profile.terms.subtitle')}>
      <article className="panel legal">
        <p>{t('profile.terms.intro')}</p>

        {[1, 2, 3].map((n) => (
          <React.Fragment key={n}>
            <h2>{t(`profile.terms.h${n}`)}</h2>
            <p>{t(`profile.terms.p${n}`)}</p>
          </React.Fragment>
        ))}
      </article>
    </LegalPage>
  );
};

export default TermsOfServicePage;
