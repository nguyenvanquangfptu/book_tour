import React, { useState } from 'react';
import { FaPhoneAlt, FaEnvelope, FaMapMarkerAlt } from 'react-icons/fa';
import axios from 'axios';
import Swal from 'sweetalert2';
import api from '../api/axiosConfig';
import { useTranslation } from 'react-i18next';
import '../styles/pages.css';

const ContactPage: React.FC = () => {
  const { t } = useTranslation();
  const [formData, setFormData] = useState({
    fullName: '',
    email: '',
    subject: '',
    message: ''
  });
  const [loading, setLoading] = useState(false);

  const handleChange = (e: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => {
    setFormData({ ...formData, [e.target.name]: e.target.value });
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    try {
      await api.post('/contacts', formData);
      Swal.fire({
        icon: 'success',
        title: t('contact.successTitle'),
        text: t('contact.successText'),
        confirmButtonColor: 'var(--primary)'
      });
      setFormData({ fullName: '', email: '', subject: '', message: '' });
    } catch (error) {
      Swal.fire({
        icon: 'error',
        title: t('contact.errorTitle'),
        text: t(axios.isAxiosError(error) && error.response?.status === 429 ? 'contact.tooManyText' : 'contact.errorText'),
        confirmButtonColor: '#ef4444'
      });
    } finally {
      setLoading(false);
    }
  };

  return (
    <div>
      <header className="page-banner">
        <div className="container">
          <h1>{t('contact.pageTitle')}</h1>
          <p>{t('contact.formDesc')}</p>
        </div>
      </header>

      <div className="page page--tinted">
        <div className="container contact-grid">
          <section className="panel">
            <h2 className="panel-title">{t('contact.sendMessage')}</h2>
            <form onSubmit={handleSubmit}>
              <div className="form-row">
                <div className="input-group">
                  <label className="input-label" htmlFor="contact-name">{t('contact.fullNameLabel')}</label>
                  <input id="contact-name" type="text" name="fullName" className="input-field" placeholder={t('contact.fullNamePlaceholder')} value={formData.fullName} onChange={handleChange} required />
                </div>
                <div className="input-group">
                  <label className="input-label" htmlFor="contact-email">{t('contact.emailLabel')}</label>
                  <input id="contact-email" type="email" name="email" className="input-field" placeholder={t('contact.emailPlaceholder')} value={formData.email} onChange={handleChange} required />
                </div>
              </div>

              <div className="input-group">
                <label className="input-label" htmlFor="contact-subject">{t('contact.subjectLabel')}</label>
                <input id="contact-subject" type="text" name="subject" className="input-field" placeholder={t('contact.subjectPlaceholder')} value={formData.subject} onChange={handleChange} required />
              </div>

              <div className="input-group">
                <label className="input-label" htmlFor="contact-message">{t('contact.messageLabel')}</label>
                <textarea id="contact-message" name="message" className="input-field" placeholder={t('contact.messagePlaceholder')} value={formData.message} onChange={handleChange} required></textarea>
              </div>

              <button type="submit" className="btn btn-primary" disabled={loading}>
                {loading ? t('contact.sending') : t('contact.sendBtn')}
              </button>
            </form>
          </section>

          <aside className="panel">
            <h2 className="panel-title">{t('contact.contactInfo')}</h2>

            <div className="contact-item">
              <FaMapMarkerAlt aria-hidden="true" />
              <div>
                <h3>{t('contact.officeAddress')}</h3>
                <p>{t('contact.addressLine1')}<br />{t('contact.addressLine2')}</p>
              </div>
            </div>

            <div className="contact-item">
              <FaPhoneAlt aria-hidden="true" />
              <div>
                <h3>{t('contact.hotline')}</h3>
                <p>+84 123 456 789<br />+84 987 654 321</p>
              </div>
            </div>

            <div className="contact-item">
              <FaEnvelope aria-hidden="true" />
              <div>
                <h3>{t('contact.email')}</h3>
                <p>vanquangqn28@gmail.com</p>
              </div>
            </div>

            <img className="contact-map" src="https://images.unsplash.com/photo-1524661135-423995f22d0b?auto=format&fit=crop&w=800&q=80" alt="" />
          </aside>
        </div>
      </div>
    </div>
  );
};

export default ContactPage;
