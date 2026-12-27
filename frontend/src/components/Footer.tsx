import React from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import '../styles/footer.css';

const Footer: React.FC = () => {
  const { t } = useTranslation();
  return (
    <footer className="footer">
      <div className="container footer-grid">
        <div>
          <Link to="/" className="footer-brand">BookTour</Link>
          <p className="footer-desc">{t('footer.desc')}</p>
        </div>

        <div>
          <h3>{t('footer.quickLinks')}</h3>
          <ul className="footer-links">
            <li><Link to="/">{t('footer.home')}</Link></li>
            <li><Link to="/tours">{t('footer.allTours')}</Link></li>
            <li><Link to="/about">{t('footer.aboutUs')}</Link></li>
            <li><Link to="/contact">{t('footer.contact')}</Link></li>
          </ul>
        </div>

        <div>
          <h3>{t('footer.support')}</h3>
          <ul className="footer-links">
            <li><Link to="/faq">{t('footer.faq')}</Link></li>
            <li><Link to="/privacy-policy">{t('footer.privacyPolicy')}</Link></li>
            <li><Link to="/terms-of-service">{t('footer.termsOfService')}</Link></li>
            <li><Link to="/refund-policy">{t('footer.refundPolicy')}</Link></li>
          </ul>
        </div>
      </div>

      <div className="footer-bottom">
        <div className="container">
          <p>&copy; {new Date().getFullYear()} {t('footer.copyright')}</p>
        </div>
      </div>
    </footer>
  );
};

export default Footer;
