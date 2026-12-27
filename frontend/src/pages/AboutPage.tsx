import React from 'react';
import { useTranslation } from 'react-i18next';
import '../styles/pages.css';

const AboutPage: React.FC = () => {
  const { t } = useTranslation();
  const teamMembers = [
    {
      name: 'Nguyễn Văn A',
      role: t('about.team.ceo'),
      image: 'https://images.unsplash.com/photo-1560250097-0b93528c311a?auto=format&fit=crop&w=300&q=80'
    },
    {
      name: 'Trần Thị B',
      role: t('about.team.manager'),
      image: 'https://images.unsplash.com/photo-1573496359142-b8d87734a5a2?auto=format&fit=crop&w=300&q=80'
    },
    {
      name: 'Lê Văn C',
      role: t('about.team.designer'),
      image: 'https://images.unsplash.com/photo-1472099645785-5658abf4ff4e?auto=format&fit=crop&w=300&q=80'
    },
    {
      name: 'Phạm Thị D',
      role: t('about.team.support'),
      image: 'https://images.unsplash.com/photo-1580489944761-15a19d654956?auto=format&fit=crop&w=300&q=80'
    }
  ];

  const reasons = ['bestPrice', 'fiveStarService', 'support247'];

  return (
    <div>
      <header className="page-banner">
        <div className="container">
          <h1>{t('about.title')}</h1>
        </div>
      </header>

      <div className="container page">
        <div className="about-grid">
          <div>
            <h2>{t('about.journeyTitle')}</h2>
            <p>{t('about.desc1')}</p>
            <p>{t('about.desc2')}</p>
            <div className="about-stats">
              <p><strong>10k+</strong>{t('about.statsCustomers')}</p>
              <p><strong>500+</strong>{t('about.statsDestinations')}</p>
            </div>
          </div>
          <img src="https://images.unsplash.com/photo-1539635278303-d4002c07eae3?auto=format&fit=crop&w=800&q=80" alt="" />
        </div>

        <section className="about-block">
          <h2>{t('about.whyChooseUs')}</h2>
          <div className="about-cards">
            {reasons.map((key) => (
              <div key={key} className="panel">
                <h3>{t(`about.${key}`)}</h3>
                <p>{t(`about.${key}Desc`)}</p>
              </div>
            ))}
          </div>
        </section>

        <section className="about-block">
          <h2>{t('about.ourTeam')}</h2>
          <p>{t('about.ourTeamDesc')}</p>
          <div className="team-grid">
            {teamMembers.map((member) => (
              <div key={member.name} className="panel team-member">
                <img src={member.image} alt="" />
                <h3>{member.name}</h3>
                <p>{member.role}</p>
              </div>
            ))}
          </div>
        </section>
      </div>
    </div>
  );
};

export default AboutPage;
