import React from 'react';
import { FaUser, FaHistory, FaLock, FaFileInvoiceDollar, FaSignOutAlt, FaHeart } from 'react-icons/fa';
import { useAuthStore } from '../../store/useAuthStore';
import { useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';

interface ProfileSidebarProps {
  activeTab: string;
  setActiveTab: (tab: string) => void;
  clearMessage: () => void;
}

const ProfileSidebar: React.FC<ProfileSidebarProps> = ({ activeTab, setActiveTab, clearMessage }) => {
  const navigate = useNavigate();
  const { t } = useTranslation();

  const handleLogout = () => {
    useAuthStore.getState().logout();
    navigate('/login');
  };

  const tabs = [
    { id: 'profile', label: t('profile.sidebar.personalInfo'), icon: <FaUser /> },
    { id: 'bookings', label: t('profile.sidebar.bookingHistory'), icon: <FaHistory /> },
    { id: 'wishlist', label: t('navbar.wishlist'), icon: <FaHeart /> },
    { id: 'password', label: t('profile.sidebar.changePassword'), icon: <FaLock /> },
    { id: 'billing', label: t('profile.sidebar.billing'), icon: <FaFileInvoiceDollar /> },
  ];

  return (
    <nav className="panel profile-nav">
      {tabs.map(tab => (
        <button
          key={tab.id}
          type="button"
          className={activeTab === tab.id ? 'is-active' : ''}
          aria-current={activeTab === tab.id}
          onClick={() => { setActiveTab(tab.id); clearMessage(); }}
        >
          {tab.icon} {tab.label}
        </button>
      ))}
      <button type="button" className="is-danger" onClick={handleLogout}>
        <FaSignOutAlt /> {t('profile.sidebar.logout')}
      </button>
    </nav>
  );
};

export default ProfileSidebar;
