import React, { useState, useEffect, useRef } from 'react';
import { Link, NavLink, useNavigate, useLocation } from 'react-router-dom';
import { FaUser, FaHistory, FaHeart, FaSignOutAlt, FaShoppingCart, FaBars, FaTimes, FaCheck } from 'react-icons/fa';
import { useAuthStore } from '../store/useAuthStore';
import { useCartStore } from '../store/useCartStore';
import { useTranslation } from 'react-i18next';
import '../styles/navbar.css';

const LANGUAGES = [
  { code: 'vi', label: 'Tiếng Việt' },
  { code: 'en', label: 'English' },
];

type OpenMenu = 'nav' | 'lang' | 'user' | null;

const Navbar: React.FC = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const headerRef = useRef<HTMLElement>(null);

  const { t, i18n } = useTranslation();
  // Menu gắn với trang đã mở nó, nên chuyển trang là tự đóng.
  const [menu, setMenu] = useState<{ name: OpenMenu; path: string }>({ name: null, path: '' });
  const openMenu = menu.path === location.pathname ? menu.name : null;
  const setOpenMenu = (name: OpenMenu) => setMenu({ name, path: location.pathname });
  const { user, isAuthenticated, logout } = useAuthStore();
  const cart = useCartStore(state => state.cart);

  const activeLanguage = i18n.language?.startsWith('en') ? 'en' : 'vi';

  const toggle = (name: Exclude<OpenMenu, null>) => setOpenMenu(openMenu === name ? null : name);

  // Bấm ra ngoài thanh đầu trang thì đóng menu.
  useEffect(() => {
    const handleClickOutside = (event: MouseEvent) => {
      if (headerRef.current && !headerRef.current.contains(event.target as Node)) {
        setMenu({ name: null, path: '' });
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  const goToProfileTab = (tab: string) => {
    navigate('/profile', { state: { tab } });
    setOpenMenu(null);
  };

  const handleLogout = () => {
    logout();
    setOpenMenu(null);
    navigate('/login');
  };

  const initial = (user?.fullName || user?.username || 'U').charAt(0).toUpperCase();

  return (
    <header className="site-header" ref={headerRef}>
      <div className="container site-header__inner">
        <button
          type="button"
          className="site-header__burger"
          aria-label={t('navbar.menu')}
          aria-expanded={openMenu === 'nav'}
          onClick={() => toggle('nav')}
        >
          {openMenu === 'nav' ? <FaTimes /> : <FaBars />}
        </button>

        <Link to="/" className="site-header__brand">BookTour</Link>

        <nav className={`site-nav ${openMenu === 'nav' ? 'is-open' : ''}`}>
          <NavLink to="/tours">{t('navbar.tours')}</NavLink>
          <NavLink to="/about">{t('navbar.about')}</NavLink>
          <NavLink to="/contact">{t('navbar.contact')}</NavLink>
        </nav>

        <div className="site-header__actions">
          <Link to="/cart" className="site-header__icon" aria-label={t('navbar.cart')}>
            <FaShoppingCart />
            {cart.length > 0 && <span className="site-header__badge">{cart.length}</span>}
          </Link>

          <div className="avatar-dropdown">
            <button type="button" className="site-header__icon site-header__lang" aria-expanded={openMenu === 'lang'} onClick={() => toggle('lang')}>
              {activeLanguage.toUpperCase()}
            </button>
            <div className={`dropdown-menu ${openMenu === 'lang' ? 'active' : ''}`}>
              {LANGUAGES.map(language => (
                <button
                  key={language.code}
                  type="button"
                  className="dropdown-item"
                  onClick={() => { i18n.changeLanguage(language.code); setOpenMenu(null); }}
                >
                  {language.label}
                  {activeLanguage === language.code && <FaCheck aria-hidden="true" />}
                </button>
              ))}
            </div>
          </div>

          {isAuthenticated && user ? (
            <div className="avatar-dropdown">
              <button type="button" className="avatar-btn" aria-label={t('navbar.profile')} aria-expanded={openMenu === 'user'} onClick={() => toggle('user')}>
                {(user.avatarUrl || user.avatar) ? <img src={user.avatarUrl || user.avatar} alt="" /> : initial}
              </button>

              <div className={`dropdown-menu ${openMenu === 'user' ? 'active' : ''}`}>
                {user.role === 'ADMIN' && (
                  <>
                    <Link to="/admin/tours" className="dropdown-item dropdown-item--accent" onClick={() => setOpenMenu(null)}>
                      {t('navbar.dashboard')}
                    </Link>
                    <div className="dropdown-divider"></div>
                  </>
                )}

                <Link to="/profile" className="dropdown-item" onClick={() => setOpenMenu(null)}>
                  <FaUser /> {t('navbar.profile')}
                </Link>
                <button type="button" className="dropdown-item" onClick={() => goToProfileTab('bookings')}>
                  <FaHistory /> {t('navbar.myBooking')}
                </button>
                <button type="button" className="dropdown-item" onClick={() => goToProfileTab('wishlist')}>
                  <FaHeart /> {t('navbar.wishlist')}
                </button>

                <div className="dropdown-divider"></div>
                <button type="button" className="dropdown-item dropdown-item--danger" onClick={handleLogout}>
                  <FaSignOutAlt /> {t('navbar.logout')}
                </button>
              </div>
            </div>
          ) : (
            <Link to="/login" className="btn btn-outline site-header__login">
              <FaUser aria-hidden="true" /> <span>{t('navbar.login')}</span>
            </Link>
          )}
        </div>
      </div>
    </header>
  );
};

export default Navbar;
