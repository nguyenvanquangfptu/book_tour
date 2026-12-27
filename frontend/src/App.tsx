import { lazy, Suspense } from 'react';
import { BrowserRouter as Router, Routes, Route, Navigate } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';

import Home from './pages/Home';
import ScrollToTop from './components/ScrollToTop';
import PublicLayout from './components/PublicLayout';
import ProtectedRoute from './components/ProtectedRoute';
import PageFallback from './components/PageFallback';

// Home nam trong bundle chinh; cac trang con lai chi tai khi nguoi dung mo toi.
const ToursPage = lazy(() => import('./pages/ToursPage'));
const AboutPage = lazy(() => import('./pages/AboutPage'));
const ContactPage = lazy(() => import('./pages/ContactPage'));
const TourDetail = lazy(() => import('./pages/TourDetail'));
const Checkout = lazy(() => import('./pages/Checkout'));
const Login = lazy(() => import('./pages/Login'));
const Register = lazy(() => import('./pages/Register'));
const ForgotPassword = lazy(() => import('./pages/ForgotPassword'));
const CartPage = lazy(() => import('./pages/CartPage'));
const ProfilePage = lazy(() => import('./pages/ProfilePage'));
const PaymentSuccess = lazy(() => import('./pages/PaymentSuccess'));
const PaymentCancel = lazy(() => import('./pages/PaymentCancel'));
const PaymentRedirect = lazy(() => import('./pages/PaymentRedirect'));
const FAQPage = lazy(() => import('./pages/FAQPage'));
const PrivacyPolicyPage = lazy(() => import('./pages/PrivacyPolicyPage'));
const TermsOfServicePage = lazy(() => import('./pages/TermsOfServicePage'));
const RefundPolicyPage = lazy(() => import('./pages/RefundPolicyPage'));
const AdminLayout = lazy(() => import('./components/admin/AdminLayout'));
const Dashboard = lazy(() => import('./pages/admin/Dashboard'));
const TourManagement = lazy(() => import('./pages/admin/TourManagement'));
const BookingManagement = lazy(() => import('./pages/admin/BookingManagement'));
const VoucherManagement = lazy(() => import('./pages/admin/VoucherManagement'));
const AccommodationManagement = lazy(() => import('./pages/admin/AccommodationManagement'));
const UtilityManagement = lazy(() => import('./pages/admin/UtilityManagement'));
const ContactManagement = lazy(() => import('./pages/admin/ContactManagement'));

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      refetchOnWindowFocus: false,
      retry: 1,
      staleTime: 5 * 60 * 1000, // 5 minutes cache
    },
  },
});

const App: React.FC = () => {
  return (
    <QueryClientProvider client={queryClient}>
      <Router>
        <ScrollToTop />
            <div className="app">
              <Suspense fallback={<PageFallback />}>
              <Routes>
                  {/* Public Routes with Navbar and Footer */}
                  <Route element={<PublicLayout />}>
                    <Route path="/" element={<Home />} />
                    <Route path="/tours" element={<ToursPage />} />
                    <Route path="/about" element={<AboutPage />} />
                    <Route path="/contact" element={<ContactPage />} />
                    <Route path="/tours/:slug" element={<TourDetail />} />
                    <Route element={<ProtectedRoute />}>
                      <Route path="/checkout/:id" element={<Checkout />} />
                      <Route path="/cart" element={<CartPage />} />
                      <Route path="/profile" element={<ProfilePage />} />
                      <Route path="/payment/pay/:bookingId" element={<PaymentRedirect />} />
                    </Route>
                    <Route path="/payment/success" element={<PaymentSuccess />} />
                    <Route path="/payment/cancel" element={<PaymentCancel />} />
                    <Route path="/login" element={<Login />} />
                    <Route path="/forgot-password" element={<ForgotPassword />} />
                    <Route path="/register" element={<Register />} />
                    <Route path="/faq" element={<FAQPage />} />
                    <Route path="/privacy-policy" element={<PrivacyPolicyPage />} />
                    <Route path="/terms-of-service" element={<TermsOfServicePage />} />
                    <Route path="/refund-policy" element={<RefundPolicyPage />} />
                  </Route>

                  {/* Admin Routes */}
                  <Route element={<ProtectedRoute requiredRole="ADMIN" />}>
                    <Route path="/admin" element={<AdminLayout />}>
                      <Route index element={<Dashboard />} />
                      <Route path="tours" element={<TourManagement />} />
                      <Route path="bookings" element={<BookingManagement />} />
                      <Route path="vouchers" element={<VoucherManagement />} />
                      <Route path="accommodations" element={<AccommodationManagement />} />
                      <Route path="utilities" element={<UtilityManagement />} />
                      <Route path="contacts" element={<ContactManagement />} />
                    </Route>
                  </Route>

                  {/* Fallback route */}
                  <Route path="*" element={<Navigate to="/" replace />} />
                </Routes>
                </Suspense>
              </div>
      </Router>
    </QueryClientProvider>
  );
}

export default App;
