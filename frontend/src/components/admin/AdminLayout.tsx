import React, { Suspense } from 'react';
import { Link, Outlet, useNavigate, useLocation } from 'react-router-dom';
import { FaMapMarkedAlt, FaTicketAlt, FaSignOutAlt, FaTachometerAlt, FaHome, FaHotel, FaStar, FaEnvelope } from 'react-icons/fa';
import { useAuthStore } from '../../store/useAuthStore';
import { useContactMessages } from '../../hooks/useContactMessages';
import '../../styles/admin.css';
import PageFallback from '../PageFallback';

const AdminLayout: React.FC = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const { data: messages = [] } = useContactMessages();
  const unresolved = messages.filter(m => m.status === 'NEW').length;

  const handleLogout = () => {
    useAuthStore.getState().logout();
    navigate('/login');
  };

  return (
    <div className="admin-layout">
      {/* Sidebar */}
      <aside className="admin-sidebar">
        <div className="admin-logo">BookTour</div>
        <nav className="admin-nav">
          <Link 
            to="/" 
            className="admin-nav-item is-home"
          >
            <FaHome /> Quay lại Trang Chủ
          </Link>
          <Link 
            to="/admin" 
            className={`admin-nav-item ${location.pathname === '/admin' ? 'active' : ''}`}
          >
            <FaTachometerAlt /> Dashboard
          </Link>
          <Link 
            to="/admin/tours" 
            className={`admin-nav-item ${location.pathname.includes('/admin/tours') ? 'active' : ''}`}
          >
            <FaMapMarkedAlt /> Quản lý Tour
          </Link>
          <Link 
            to="/admin/accommodations" 
            className={`admin-nav-item ${location.pathname.includes('/admin/accommodations') ? 'active' : ''}`}
          >
            <FaHotel /> Quản lý Nơi lưu trú
          </Link>
          <Link 
            to="/admin/utilities" 
            className={`admin-nav-item ${location.pathname.includes('/admin/utilities') ? 'active' : ''}`}
          >
            <FaStar /> Quản lý Tiện ích
          </Link>
          <Link 
            to="/admin/bookings" 
            className={`admin-nav-item ${location.pathname.includes('/admin/bookings') ? 'active' : ''}`}
          >
            <FaTicketAlt /> Quản lý Đơn Hàng
          </Link>
          <Link 
            to="/admin/vouchers" 
            className={`admin-nav-item ${location.pathname.includes('/admin/vouchers') ? 'active' : ''}`}
          >
            <FaTicketAlt /> Quản lý Voucher
          </Link>
          <Link 
            to="/admin/contacts" 
            className={`admin-nav-item ${location.pathname.includes('/admin/contacts') ? 'active' : ''}`}
          >
            <FaEnvelope /> Tin nhắn liên hệ
            {unresolved > 0 && <span className="admin-nav-badge" aria-label={`${unresolved} tin chưa xử lý`}>{unresolved}</span>}
          </Link>
        </nav>
        <div className="admin-sidebar-footer">
          <button onClick={handleLogout} className="btn-logout">
            <FaSignOutAlt /> Đăng xuất
          </button>
        </div>
      </aside>

      {/* Main Content */}
      <main className="admin-main">
        <header className="admin-topbar">
          <div className="topbar-right">
            <span>Xin chào, Admin</span>
          </div>
        </header>
        <div className="admin-content">
          <Suspense fallback={<PageFallback />}>
            <Outlet />
          </Suspense>
        </div>
      </main>
    </div>
  );
};

export default AdminLayout;
