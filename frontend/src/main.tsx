import React from 'react'
import ReactDOM from 'react-dom/client'
// Mot file CSS duy nhat, dung thu tu nay: nhieu trang dang muon class cua nhau
// (vd VoucherManagement dung .badge cua tourDetail.css). Khong tach theo trang.
import './styles/tourCard.css'
import './styles/pages.css'
import './styles/home.css'
import './styles/searchBar.css'
import './styles/toursPage.css'
import './styles/tourDetail.css'
import './styles/checkout.css'
import './styles/auth.css'
import './styles/navbar.css'
import './styles/footer.css'
import './styles/admin.css'
import './styles/index.css'
import './styles/components.css'
import App from './App.tsx'
import './i18n';

import { GoogleOAuthProvider } from '@react-oauth/google';

const clientId = import.meta.env.VITE_GOOGLE_CLIENT_ID || 'YOUR_GOOGLE_CLIENT_ID_HERE';

ReactDOM.createRoot(document.getElementById('root')!).render(
  <React.StrictMode>
    <GoogleOAuthProvider clientId={clientId}>
      <App />
    </GoogleOAuthProvider>
  </React.StrictMode>,
)
