import React from 'react';
import '../styles/pages.css';

interface LegalPageProps {
  title: string;
  subtitle: string;
  children: React.ReactNode;
}

/** Khung chung của các trang chỉ có chữ: câu hỏi thường gặp, điều khoản, chính sách. */
const LegalPage: React.FC<LegalPageProps> = ({ title, subtitle, children }) => (
  <div>
    <header className="page-banner">
      <div className="container narrow">
        <h1>{title}</h1>
        <p>{subtitle}</p>
      </div>
    </header>
    <div className="page page--tinted">
      <div className="container narrow">{children}</div>
    </div>
  </div>
);

export default LegalPage;
