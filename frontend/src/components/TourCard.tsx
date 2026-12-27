import React, { useState, useEffect, useRef } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { FaRegHeart, FaHeart, FaStar, FaMapMarkerAlt, FaRegCalendarAlt, FaRegClock, FaRoute } from 'react-icons/fa';
import { useTranslation } from 'react-i18next';
import { formatPrice } from '../utils/formatPrice';
import { formatDate } from '../utils/formatDate';
import { useWishlistStore } from '../store/useWishlistStore';
import { useAuthStore } from '../store/useAuthStore';
import Swal from 'sweetalert2';
import '../styles/tourCard.css';

const FALLBACK_IMAGE =
  'https://images.unsplash.com/photo-1476514525535-07fb3b4ae5f1?auto=format&fit=crop&w=1000&q=80';

export interface TourCardData {
  id: number;
  slug?: string;
  title: string;
  price?: number;
  imageUrl?: string;
  images?: string[];
  destination?: string;
  duration?: string | number;
  transport?: string;
  /** null: chưa có đoàn nào nhận khách. Bỏ trống: nơi gọi không biết. */
  nextDeparture?: string | null;
  rating?: number;
  reviewCount?: number;
}

interface TourProps {
  tour: TourCardData;
  /** 'grid': thẻ đứng trong lưới. 'row': hàng ngang trong danh sách kết quả. */
  layout?: 'grid' | 'row';
}

const TourCard: React.FC<TourProps> = ({ tour, layout = 'grid' }) => {
  const navigate = useNavigate();
  const { t } = useTranslation();
  const [hasError, setHasError] = useState(false);
  const [currentImageIndex, setCurrentImageIndex] = useState(0);
  const hoverIntervalRef = useRef<ReturnType<typeof setInterval> | null>(null);
  const { isInWishlist, toggleWishlist } = useWishlistStore();
  const isAuthenticated = useAuthStore(state => state.isAuthenticated);

  const detailPath = `/tours/${tour.slug || tour.id}`;
  const saved = isInWishlist(tour.id);
  const reviewCount: number = tour.reviewCount ?? 0;

  const images: string[] = tour.images && tour.images.length > 0 ? [...tour.images] : [];
  if (tour.imageUrl && !images.includes(tour.imageUrl)) {
    images.unshift(tour.imageUrl);
  }
  if (images.length === 0) {
    images.push(FALLBACK_IMAGE);
  }

  const handleWishlistClick = (e: React.MouseEvent) => {
    e.stopPropagation();

    // Wishlist gio luu o server theo tai khoan, khong con luu trong trinh
    // duyet nua -> phai dang nhap moi dung duoc.
    if (!isAuthenticated) {
      Swal.fire({
        icon: 'info',
        title: 'Yêu cầu đăng nhập',
        text: 'Vui lòng đăng nhập để lưu tour vào danh sách yêu thích.',
        showCancelButton: true,
        confirmButtonText: 'Đăng nhập',
        cancelButtonText: 'Hủy',
        confirmButtonColor: 'var(--primary)'
      }).then((result) => {
        if (result.isConfirmed) navigate('/login');
      });
      return;
    }

    toggleWishlist({
      id: tour.id,
      title: tour.title,
      price: tour.price ?? 0,
      imageUrl: tour.imageUrl || FALLBACK_IMAGE,
      destination: tour.destination ?? '',
      duration: String(tour.duration ?? '')
    });
  };

  const stopSlideshow = () => {
    if (hoverIntervalRef.current) {
      clearInterval(hoverIntervalRef.current);
      hoverIntervalRef.current = null;
    }
  };

  const handleMouseEnter = () => {
    if (images.length > 1 && !hoverIntervalRef.current) {
      hoverIntervalRef.current = setInterval(() => {
        setCurrentImageIndex((prev) => (prev + 1) % images.length);
        setHasError(false);
      }, 1200);
    }
  };

  const handleMouseLeave = () => {
    stopSlideshow();
    setCurrentImageIndex(0); // Trở về ảnh đầu tiên khi ngừng hover
  };

  useEffect(() => stopSlideshow, []);

  return (
    <article className={`tour-card tour-card--${layout}`} onClick={() => navigate(detailPath)}>
      <div className="tour-card__media" onMouseEnter={handleMouseEnter} onMouseLeave={handleMouseLeave}>
        <img
          src={hasError ? FALLBACK_IMAGE : images[currentImageIndex]}
          alt={tour.title}
          loading="lazy"
          onError={() => setHasError(true)}
        />
        <button
          type="button"
          className={`tour-card__wish ${saved ? 'is-saved' : ''}`}
          aria-label={t('navbar.wishlist')}
          aria-pressed={saved}
          onClick={handleWishlistClick}
        >
          {saved ? <FaHeart /> : <FaRegHeart />}
        </button>
        {images.length > 1 && (
          <div className="tour-card__dots">
            {images.map((_, idx) => (
              <span
                key={idx}
                className={idx === currentImageIndex ? 'is-active' : ''}
                onClick={(e) => {
                  e.stopPropagation();
                  setCurrentImageIndex(idx);
                  setHasError(false);
                }}
              ></span>
            ))}
          </div>
        )}
      </div>

      <div className="tour-card__body">
        {tour.destination && (
          <div className="tour-card__place">
            <FaMapMarkerAlt aria-hidden="true" /> {tour.destination}
          </div>
        )}
        <h3 className="tour-card__title" title={tour.title}>
          <Link to={detailPath} onClick={(e) => e.stopPropagation()}>{tour.title}</Link>
        </h3>
        {reviewCount > 0 ? (
          <div className="tour-card__rating">
            <FaStar aria-hidden="true" /> <strong>{Number(tour.rating).toFixed(1)}</strong>
            <span>({reviewCount} {t('tourCard.reviews')})</span>
          </div>
        ) : (
          <div className="tour-card__rating tour-card__rating--none">{t('tourCard.noReviews')}</div>
        )}
        <ul className="tour-card__meta">
          {tour.duration && <li><FaRegClock aria-hidden="true" /> {tour.duration}</li>}
          {tour.transport && <li><FaRoute aria-hidden="true" /> {tour.transport}</li>}
          {tour.nextDeparture !== undefined && (
            <li>
              <FaRegCalendarAlt aria-hidden="true" />{' '}
              {tour.nextDeparture ? t('tourCard.nextDeparture', { date: formatDate(tour.nextDeparture) }) : t('tourCard.noDeparture')}
            </li>
          )}
        </ul>
      </div>

      <div className="tour-card__side">
        <div className="tour-card__price">{tour.price ? formatPrice(tour.price) : '0 đ'}</div>
        <Link to={detailPath} className="btn btn-cta" onClick={(e) => e.stopPropagation()}>
          {t('tourCard.bookNow')}
        </Link>
      </div>
    </article>
  );
};

export default TourCard;
