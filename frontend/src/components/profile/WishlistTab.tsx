import React from 'react';
import { useTranslation } from 'react-i18next';
import { formatPrice } from '../../utils/formatPrice';
import { useWishlistStore } from '../../store/useWishlistStore';
import { Link } from 'react-router-dom';
import { FaTrash, FaMapMarkerAlt, FaClock } from 'react-icons/fa';

const WishlistTab: React.FC = () => {
  const { t } = useTranslation();
  const { wishlist, removeFromWishlist } = useWishlistStore();

  return (
    <div>
      <h2 className="panel-title">{t('navbar.wishlist')}</h2>

      {wishlist.length === 0 ? (
        <div className="empty-state">
          <p>Danh sách yêu thích của bạn đang trống.</p>
          <Link to="/tours" className="btn btn-primary">Khám phá Tours</Link>
        </div>
      ) : (
        <div className="wishlist-grid">
          {wishlist.map((item) => (
            <article key={item.id} className="wishlist-card">
              <img src={item.imageUrl} alt={item.title} />
              <button type="button" onClick={() => removeFromWishlist(item.id)} title="Bỏ yêu thích" aria-label="Bỏ yêu thích">
                <FaTrash />
              </button>
              <div className="wishlist-card__body">
                <h3>{item.title}</h3>
                <p>
                  <span><FaMapMarkerAlt /> {item.destination}</span>
                  <span><FaClock /> {item.duration}</span>
                </p>
                <div className="wishlist-card__foot">
                  <strong>{formatPrice(item.price)}</strong>
                  <Link to={`/tours/${item.slug || item.id}`} className="btn btn-outline btn-sm">Chi tiết</Link>
                </div>
              </div>
            </article>
          ))}
        </div>
      )}
    </div>
  );
};

export default WishlistTab;
