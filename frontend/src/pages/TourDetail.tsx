import React, { useState, useEffect } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { FaMapMarkerAlt, FaStar, FaRegClock, FaCheckCircle, FaTimesCircle, FaShoppingCart, FaHeart, FaRoute } from 'react-icons/fa';
import Swal from 'sweetalert2';
import { useQuery } from '@tanstack/react-query';
import { TourService } from '../services/TourService';
import { useCartStore } from '../store/useCartStore';
import { useWishlistStore } from '../store/useWishlistStore';
import { useAuthStore } from '../store/useAuthStore';
import TourCard from '../components/TourCard';
import api from '../api/axiosConfig';
import { formatPrice } from '../utils/formatPrice';
import { useTranslation } from 'react-i18next';
import '../styles/tourDetail.css';

const FALLBACK_IMAGE = 'https://images.unsplash.com/photo-1528127269322-539801943592?auto=format&fit=crop&w=1000&q=80';

const TourDetail: React.FC = () => {
  const { t } = useTranslation();
  const { slug } = useParams<{ slug: string }>();
  const navigate = useNavigate();
  
  const { cart, addToCart } = useCartStore();
  const { isInWishlist, toggleWishlist } = useWishlistStore();
  const currentUser = useAuthStore(state => state.user);
  
  const [showAllReviews, setShowAllReviews] = useState(false);
  const [editingReviewId, setEditingReviewId] = useState<number | null>(null);
  const [editReviewData, setEditReviewData] = useState({ rating: 5, comment: '' });
  const [isSubmittingReview, setIsSubmittingReview] = useState(false);
  
  // Booking Form State
  const [guests, setGuests] = useState(1);
  const [startDate, setStartDate] = useState('');

  // 1. Fetch Tour Detail
  const { data: tour, isLoading: tourLoading } = useQuery({
    queryKey: ['tour', slug],
    queryFn: () => TourService.getTourBySlug(slug!),
    enabled: !!slug,
  });

  const tourId = tour?.id;

  // 2. Fetch Reviews
  const { data: reviews = [] } = useQuery({
    queryKey: ['reviews', tourId],
    queryFn: () => TourService.getTourReviews(tourId!),
    enabled: !!tourId,
  });

  // 3. Fetch Related Tours
  const { data: relatedToursResponse } = useQuery({
    queryKey: ['relatedTours', tour?.destination],
    queryFn: () => TourService.getTours(0, 4, '', tour?.destination, '', '', undefined, 'id', 'ASC', [], [], 'ACTIVE,SOLD_OUT'),
    enabled: !!tour?.destination,
  });
  const relatedTours = (relatedToursResponse?.content || []).filter((t: any) => t.id !== tourId).slice(0, 3);

  // 4. Fetch Available Slots
  const { data: availableSlotsForDate = null } = useQuery({
    queryKey: ['tourSlots', tourId, startDate],
    queryFn: async () => {
      const res: any = await api.get(`/tours/${tourId}/schedules?date=${startDate}`);
      return res.data; // res is already the response body due to axios interceptor
    },
    enabled: !!(startDate && tourId),
    staleTime: 0, // Always fetch fresh slot data
  });

  // Gallery State
  const [showGallery, setShowGallery] = useState(false);
  const [currentImageIndex, setCurrentImageIndex] = useState(0);

  useEffect(() => {
    // Scroll to top when loading new tour
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }, [slug]);

  const handleBooking = (e: React.FormEvent) => {
    e.preventDefault();
    if (!currentUser) {
      Swal.fire({
        icon: 'info',
        title: 'Yêu cầu đăng nhập',
        text: 'Vui lòng đăng nhập để tiếp tục đặt tour.',
        showCancelButton: true,
        confirmButtonText: 'Đăng nhập',
        cancelButtonText: 'Hủy',
        confirmButtonColor: 'var(--primary)'
      }).then((result) => {
        if (result.isConfirmed) {
          navigate('/login', { state: { from: `/tours/${slug}` } });
        }
      });
      return;
    }
    if (guests <= 0) {
      Swal.fire({
        icon: 'warning',
        title: 'Số lượng không hợp lệ',
        text: 'Vui lòng chọn số lượng khách ít nhất là 1.',
        confirmButtonColor: 'var(--primary)'
      });
      return;
    }
    if (isSoldOut) {
      Swal.fire({
        icon: 'warning',
        title: 'Tour Đã Hết Chỗ',
        text: 'Rất tiếc, tour này hiện tại đã hết chỗ. Vui lòng chọn ngày khởi hành khác hoặc tham khảo các tour tương tự.',
        confirmButtonColor: 'var(--primary)'
      });
      return;
    }
    if (!startDate) {
      Swal.fire({
        icon: 'warning',
        title: t('tourDetail.noDateAlert'),
        text: t('tourDetail.noDateText'),
        confirmButtonColor: 'var(--primary)'
      });
      return;
    }

    const selected = new Date(startDate);
    const today = new Date();
    today.setHours(0, 0, 0, 0);
    selected.setHours(0, 0, 0, 0);

    if (selected <= today) {
      Swal.fire({
        icon: 'warning',
        title: t('tourDetail.invalidDateTitle'),
        text: t('tourDetail.invalidDateText'),
        confirmButtonColor: 'var(--primary)'
      });
      return;
    }
    navigate(`/checkout/${tour.slug || tour.id}`, { 
      state: { 
        tourId: tour.id, 
        guests, 
        startDate, 
        totalPrice: tour.price * guests,
        tourTitle: tour.title
      } 
    });
  };

  const handleAddToCart = async () => {
    if (!currentUser) {
      Swal.fire({
        icon: 'info',
        title: 'Yêu cầu đăng nhập',
        text: 'Vui lòng đăng nhập để thêm tour vào giỏ hàng.',
        showCancelButton: true,
        confirmButtonText: 'Đăng nhập',
        cancelButtonText: 'Hủy',
        confirmButtonColor: 'var(--primary)'
      }).then((result) => {
        if (result.isConfirmed) {
          navigate('/login', { state: { from: `/tours/${slug}` } });
        }
      });
      return;
    }
    if (guests <= 0) {
      Swal.fire({
        icon: 'warning',
        title: 'Số lượng không hợp lệ',
        text: 'Vui lòng chọn số lượng khách ít nhất là 1.',
        confirmButtonColor: 'var(--primary)'
      });
      return;
    }
    if (isSoldOut) {
      Swal.fire({
        icon: 'warning',
        title: 'Tour Đã Hết Chỗ',
        text: 'Rất tiếc, tour này hiện tại đã hết chỗ. Vui lòng chọn ngày khởi hành khác hoặc tham khảo các tour tương tự.',
        confirmButtonColor: 'var(--primary)'
      });
      return;
    }
    if (!startDate) {
      Swal.fire({
        icon: 'warning',
        title: t('tourDetail.noDateCartTitle'),
        text: t('tourDetail.noDateCartText'),
        confirmButtonColor: 'var(--primary)'
      });
      return;
    }

    const selected = new Date(startDate);
    const today = new Date();
    today.setHours(0, 0, 0, 0);
    selected.setHours(0, 0, 0, 0);

    if (selected <= today) {
      Swal.fire({
        icon: 'warning',
        title: t('tourDetail.invalidDateTitle'),
        text: t('tourDetail.invalidDateText'),
        confirmButtonColor: 'var(--primary)'
      });
      return;
    }
    
    const existingItem = cart.find(item => item.tourId === tour.id && item.startDate === startDate);
    const totalRequested = guests + (existingItem ? existingItem.guests : 0);

    if (totalRequested > slotsLeft) {
      Swal.fire({
        icon: 'warning',
        title: 'Vượt quá số lượng',
        text: `Bạn đã có ${existingItem ? existingItem.guests : 0} vé trong giỏ hàng. Số chỗ trống còn lại cho ngày này chỉ là ${slotsLeft}.`,
        confirmButtonColor: 'var(--primary)'
      });
      return;
    }

    try {
      await addToCart({
        tourId: tour.id,
        tourTitle: tour.title,
        price: tour.price,
        imageUrl: tour.imageUrl || FALLBACK_IMAGE,
        guests: guests,
        startDate: startDate
      });
      
      const isExisting = cart.some(item => item.tourId === tour.id && item.startDate === startDate);
      const newCount = isExisting ? cart.length : cart.length + 1;

      Swal.fire({
        icon: 'success',
        title: t('tourDetail.successTitle'),
        html: t('tourDetail.addCartSuccess', { count: newCount }),
        confirmButtonColor: 'var(--primary)'
      });
    } catch (error) {
      Swal.fire({
        icon: 'error',
        title: 'Lỗi',
        text: 'Đã có lỗi xảy ra khi thêm vào giỏ hàng. Vui lòng thử lại sau.',
        confirmButtonColor: '#ef4444'
      });
    }
  };

  if (tourLoading) {
    return <div className="container page">{t('tourDetail.loading')}</div>;
  }

  if (!tour) {
    return <div className="container page empty-state">{t('tourDetail.notFound')}</div>;
  }

  const images: string[] = tour.images ? [...tour.images] : [];
  if (tour.imageUrl && !images.includes(tour.imageUrl)) {
    images.unshift(tour.imageUrl);
  }

  // Calculate dynamic rating based on fetched reviews
  const avgRating = reviews.length > 0 
    ? (reviews.reduce((acc: number, curr: any) => acc + curr.rating, 0) / reviews.length).toFixed(1) 
    : (tour.rating || 0).toFixed(1);
  const reviewCount = reviews.length > 0 ? reviews.length : (tour.reviewCount || 0);

  const scrollToSection = (id: string) => {
    document.getElementById(id)?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  };

  const slotsLeft = startDate 
    ? (availableSlotsForDate !== null ? availableSlotsForDate : (tour.availableSlots || 0))
    : (tour.availableSlots || 0);

  const isSoldOut = tour.status === 'SOLD_OUT' || slotsLeft <= 0;
  // Chỉ giục khách khi chỗ thực sự sắp hết.
  const isAlmostFull = !isSoldOut && slotsLeft <= 5;

  const slotsMessage = isSoldOut
    ? t(startDate ? 'tourDetail.soldOutBadge' : 'tourDetail.soldOutGeneral')
    : isAlmostFull
      ? t(startDate ? 'tourDetail.sellingFast' : 'tourDetail.slotsLeftGeneral', { slots: slotsLeft })
      : t(startDate ? 'tourDetail.slotsForDate' : 'tourDetail.slotsGeneral', { slots: slotsLeft });

  const saved = isInWishlist(tour.id);

  const handleToggleWishlist = () => {
    if (!currentUser) {
      Swal.fire({
        icon: 'info',
        title: 'Yêu cầu đăng nhập',
        text: 'Vui lòng đăng nhập để lưu tour vào danh sách yêu thích.',
        showCancelButton: true,
        confirmButtonText: 'Đăng nhập',
        cancelButtonText: 'Hủy',
        confirmButtonColor: 'var(--primary)'
      }).then((result) => {
        if (result.isConfirmed) navigate('/login', { state: { from: `/tours/${slug}` } });
      });
      return;
    }
    toggleWishlist({
      id: tour.id,
      title: tour.title,
      price: tour.price,
      imageUrl: tour.imageUrl || (tour.images && tour.images[0]) || FALLBACK_IMAGE,
      destination: tour.destination,
      duration: tour.duration
    });
  };

  const openGallery = (index: number) => {
    setCurrentImageIndex(index);
    setShowGallery(true);
  };

  const stepGallery = (step: number) => {
    setCurrentImageIndex(prev => (prev + step + images.length) % images.length);
  };

  const utilities = (tour.utilities || []).filter((u: any) => u.isActive !== false);
  const included: string[] = [...utilities.map((u: any) => u.name), ...(tour.highlights || [])];
  const excluded = ['vat', 'personalExpenses', 'tips', 'singleSupplement'];

  return (
    <div className="tour-detail">
      <div className="container">
        <header className="tour-detail__header">
          <div>
            <h1>{tour.title}</h1>
            <ul className="tour-detail__meta">
              <li>
                {reviewCount > 0 ? (
                  <>
                    <FaStar className="star-on" aria-hidden="true" /> <strong>{avgRating}</strong>
                    <button type="button" className="tour-detail__link" onClick={() => scrollToSection('reviews-section')}>
                      ({reviewCount} {t('tourDetail.reviews')})
                    </button>
                  </>
                ) : t('tourCard.noReviews')}
              </li>
              <li><FaMapMarkerAlt aria-hidden="true" /> {tour.destination}</li>
              <li><FaRegClock aria-hidden="true" /> {tour.duration}</li>
              {tour.transport && <li><FaRoute aria-hidden="true" /> {tour.transport}</li>}
            </ul>
          </div>
          <button type="button" className={`btn btn-secondary tour-detail__save ${saved ? 'is-saved' : ''}`} aria-pressed={saved} onClick={handleToggleWishlist}>
            <FaHeart aria-hidden="true" /> {saved ? t('tourDetail.saved') : t('tourDetail.saveTour')}
          </button>
        </header>

        {images.length > 0 && (
          <div className={`tour-gallery tour-gallery--${Math.min(images.length, 5)}`}>
            {images.slice(0, 5).map((src, index) => (
              <button key={`${src}-${index}`} type="button" className="tour-gallery__item" onClick={() => openGallery(index)}>
                <img src={src} alt={`${tour.title} ${index + 1}`} />
              </button>
            ))}
            {images.length > 1 && (
              <button type="button" className="btn btn-secondary tour-gallery__all" onClick={() => openGallery(0)}>
                {t('tourDetail.viewAllPhotos')} ({images.length})
              </button>
            )}
          </div>
        )}

        <div className="tour-detail__layout">
          <div className="tour-detail__main">
            {tour.description && (
              <section className="panel">
                <h2 className="panel-title">{t('tourDetail.overview')}</h2>
                <p className="tour-detail__desc">{tour.description}</p>
              </section>
            )}

            <section className="panel">
              <h2 className="panel-title">{t('tourDetail.whatsIncluded')}</h2>
              <div className="tour-detail__inclusions">
                <div>
                  <h3>{t('tourDetail.included')}</h3>
                  <ul className="tour-detail__list tour-detail__list--yes">
                    {included.length > 0
                      ? included.map((name, index) => <li key={`${name}-${index}`}><FaCheckCircle aria-hidden="true" /> {name}</li>)
                      : <li>{t('tourDetail.updating')}</li>}
                  </ul>
                </div>
                <div>
                  <h3>{t('tourDetail.excluded')}</h3>
                  <ul className="tour-detail__list tour-detail__list--no">
                    {excluded.map(key => <li key={key}><FaTimesCircle aria-hidden="true" /> {t(`tourDetail.${key}`)}</li>)}
                  </ul>
                </div>
              </div>
            </section>

            {tour.itinerary && tour.itinerary.length > 0 && (
              <section className="panel">
                <h2 className="panel-title">{t('tourDetail.itinerary')}</h2>
                <ol className="tour-timeline">
                  {tour.itinerary.map((item: any, idx: number) => {
                    const dayText = String(item.day).toLowerCase().includes(t('tourDetail.day').toLowerCase()) ? item.day : `${t('tourDetail.day')} ${item.day}`;
                    return (
                      <li key={idx}>
                        <strong>{dayText}: {item.title}</strong>
                        <p>{item.description}</p>
                      </li>
                    );
                  })}
                </ol>
              </section>
            )}

            <section id="reviews-section" className="panel">
              <h2 className="panel-title">{t('tourDetail.customerReviews')}</h2>

              {reviews.length > 0 ? (
                <>
                  <p className="tour-reviews__score">
                    <strong>{avgRating}</strong> <FaStar className="star-on" aria-hidden="true" />
                    <span>{reviews.length} {t('tourDetail.reviews')}</span>
                  </p>
                  <div className="tour-reviews">
                    {(showAllReviews ? reviews : reviews.slice(0, 4)).map((review: any) => (
                      <article key={review.id} className="tour-review">
                        <header>
                          {review.avatar ? (
                            <img src={review.avatar} alt="" className="tour-review__avatar" />
                          ) : (
                            <span className="tour-review__avatar">{(review.fullName || 'U').charAt(0).toUpperCase()}</span>
                          )}
                          <div>
                            <h4>{review.fullName || 'Khách hàng'}</h4>
                            <time>{new Date(review.createdAt || Date.now()).toLocaleDateString('vi-VN')}</time>
                          </div>
                          <span className="tour-review__stars" role="img" aria-label={`${review.rating}/5`}>
                            {[1, 2, 3, 4, 5].map(star => <FaStar key={star} className={star <= review.rating ? 'star-on' : 'star-off'} />)}
                          </span>
                        </header>

                        {editingReviewId === review.id ? (
                          <div className="tour-review__edit">
                            <div className="tour-review__pick">
                              {[1, 2, 3, 4, 5].map(star => (
                                <button key={star} type="button" aria-label={`${star}/5`} onClick={() => setEditReviewData({ ...editReviewData, rating: star })}>
                                  <FaStar className={star <= editReviewData.rating ? 'star-on' : 'star-off'} />
                                </button>
                              ))}
                            </div>
                            <textarea
                              className="input-field"
                              value={editReviewData.comment}
                              onChange={(e) => setEditReviewData({ ...editReviewData, comment: e.target.value })}
                            />
                            <div className="tour-review__actions">
                              <button
                                type="button"
                                className="btn btn-primary"
                                disabled={isSubmittingReview}
                                onClick={async () => {
                                  try {
                                    setIsSubmittingReview(true);
                                    await api.put(`/reviews/${review.id}`, { tourId: tour.id, rating: editReviewData.rating, comment: editReviewData.comment });
                                    setEditingReviewId(null);
                                    window.location.reload();
                                    Swal.fire({ icon: 'success', title: t('tourDetail.updateSuccess'), showConfirmButton: false, timer: 1500 });
                                  } catch {
                                    Swal.fire({ icon: 'error', title: t('tourDetail.errorTitle'), text: t('tourDetail.updateError') });
                                  } finally {
                                    setIsSubmittingReview(false);
                                  }
                                }}
                              >
                                {isSubmittingReview ? t('tourDetail.saving') : t('tourDetail.save')}
                              </button>
                              <button type="button" className="btn btn-secondary" onClick={() => setEditingReviewId(null)}>
                                {t('tourDetail.cancel')}
                              </button>
                            </div>
                          </div>
                        ) : (
                          <>
                            <p>{review.comment}</p>
                            {currentUser && currentUser.id === review.userId && (
                              <button
                                type="button"
                                className="tour-detail__link"
                                onClick={() => {
                                  setEditingReviewId(review.id);
                                  setEditReviewData({ rating: review.rating, comment: review.comment });
                                }}
                              >
                                {t('tourDetail.edit')}
                              </button>
                            )}
                          </>
                        )}
                      </article>
                    ))}
                  </div>
                  {reviews.length > 4 && (
                    <div className="tour-reviews__more">
                      <button type="button" className="btn btn-outline" onClick={() => setShowAllReviews(!showAllReviews)}>
                        {showAllReviews ? t('tourDetail.showLess') : t('tourDetail.showAllReviews', { count: reviews.length })}
                      </button>
                    </div>
                  )}
                </>
              ) : (
                <p className="tour-detail__desc">{t('tourDetail.noReviews')}</p>
              )}
            </section>
          </div>

          <aside id="booking-card" className="tour-detail__aside">
            <div className="panel booking-card">
              <p className="booking-card__price">
                {formatPrice(tour.price)} <span>{t('tourDetail.perPerson')}</span>
              </p>
              <p className={`booking-card__slots ${isSoldOut || isAlmostFull ? 'is-urgent' : ''}`}>{slotsMessage}</p>

              <form onSubmit={handleBooking}>
                <div className="input-group">
                  <label className="input-label" htmlFor="departure-date">{t('tourDetail.departureDate')}</label>
                  <input
                    id="departure-date"
                    className="input-field"
                    type="date"
                    value={startDate}
                    onChange={(e) => setStartDate(e.target.value)}
                    min={new Date().toISOString().split('T')[0]}
                    required
                  />
                </div>

                <div className="input-group">
                  <label className="input-label" htmlFor="guest-count">{t('tourDetail.passengers')}</label>
                  <input
                    id="guest-count"
                    className="input-field"
                    type="number"
                    min="1"
                    max={slotsLeft > 0 ? slotsLeft : 1}
                    value={guests}
                    onChange={(e) => setGuests(parseInt(e.target.value))}
                    required
                    disabled={isSoldOut}
                  />
                </div>

                <dl className="booking-card__summary">
                  <div><dt>{t('tourDetail.priceFor', { guests })}</dt><dd>{formatPrice(tour.price * guests)}</dd></div>
                  <div><dt>{t('tourDetail.taxAndFee')}</dt><dd>{t('tourDetail.free')}</dd></div>
                  <div className="is-total"><dt>{t('tourDetail.totalAmount')}</dt><dd>{formatPrice(tour.price * guests)}</dd></div>
                </dl>

                {/* Vẫn bấm được khi hết chỗ: handleBooking giải thích lý do. */}
                <button type="submit" className={`btn btn-cta btn-block ${isSoldOut ? 'is-sold-out' : ''}`}>
                  {isSoldOut ? t('tourDetail.soldOutBtn') : t('tourDetail.bookNow')}
                </button>
                <button type="button" onClick={handleAddToCart} className={`btn btn-outline btn-block ${isSoldOut ? 'is-sold-out' : ''}`}>
                  <FaShoppingCart aria-hidden="true" /> {t('tourDetail.addToCart')}
                </button>
              </form>
            </div>
          </aside>
        </div>

        {relatedTours.length > 0 && (
          <section className="tour-detail__related">
            <h2>{t('tourDetail.relatedTours')}</h2>
            <div>
              {relatedTours.map((related: any) => <TourCard key={related.id} tour={related} />)}
            </div>
          </section>
        )}
      </div>

      {/* Màn hình hẹp: thẻ đặt chỗ nằm tận cuối trang nên cần nút nổi. */}
      <div className="tour-detail__bar">
        <strong>{formatPrice(tour.price)} <span>{t('tourDetail.perPerson')}</span></strong>
        <button type="button" className="btn btn-cta" onClick={() => scrollToSection('booking-card')}>{t('tourDetail.bookNow')}</button>
      </div>

      {showGallery && (
        <div className="tour-lightbox" role="dialog" aria-modal="true">
          <button type="button" className="tour-lightbox__close" aria-label={t('tourDetail.closeGallery')} onClick={() => setShowGallery(false)}><FaTimesCircle /></button>
          <img src={images[currentImageIndex]} alt={`${tour.title} ${currentImageIndex + 1}`} />
          <div className="tour-lightbox__nav">
            <button type="button" aria-label={t('tourDetail.prevPhoto')} onClick={() => stepGallery(-1)}>&#8249;</button>
            <span>{currentImageIndex + 1} / {images.length}</span>
            <button type="button" aria-label={t('tourDetail.nextPhoto')} onClick={() => stepGallery(1)}>&#8250;</button>
          </div>
        </div>
      )}
    </div>
  );
};

export default TourDetail;
