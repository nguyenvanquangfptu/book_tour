import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { FaStar } from 'react-icons/fa';
import { useQuery } from '@tanstack/react-query';
import TourCard from '../components/TourCard';
import SearchBar, { type SearchValues } from '../components/SearchBar';
import { TourService } from '../services/TourService';
import { ReviewService } from '../services/ReviewService';
import { useTourOptions } from '../hooks/useTourOptions';
import { useTours } from '../hooks/useTours';
import { useTranslation } from 'react-i18next';
import '../styles/home.css';

/** Khop voi PopularDestinationResponse ben backend - dung ba truong, khong co id. */
interface PopularDestination {
  name: string;
  count: number;
  image: string;
}

const FALLBACK_DESTINATION_IMAGE =
  'https://images.unsplash.com/photo-1476514525535-07fb3b4ae5f1?auto=format&fit=crop&w=800&q=80';

const Stars: React.FC<{ rating: number }> = ({ rating }) => (
  <div className="home-review__stars" role="img" aria-label={`${rating}/5`}>
    {[1, 2, 3, 4, 5].map(star => (
      <FaStar key={star} className={star <= rating ? 'is-on' : ''} />
    ))}
  </div>
);

const Home: React.FC = () => {
  const navigate = useNavigate();
  const { t } = useTranslation();

  const [search, setSearch] = useState<SearchValues>({ destination: '', checkIn: '', checkOut: '', guests: '2' });

  // 1. Fetch Popular Destinations
  //
  // Khai bao kieu that thay vi `any`: chinh cai `any` la ly do `dest.id` khong
  // ton tai van bien dich sach, va hang tag ben duoi dieu huong toi
  // /tours?destination=undefined suot mot thoi gian ma tsc van xanh.
  // PopularDestinationResponse ben backend chi co dung ba truong nay.
  const { data: popularDestinations = [] } = useQuery<PopularDestination[]>({
    queryKey: ['popularDestinations'],
    queryFn: () => TourService.getPopularDestinations(4),
  });

  // 2. Fetch Tour Options (Cached globally)
  const { data: tourOptions } = useTourOptions();
  const allDestinations = tourOptions?.destinations || [];

  // 3. Fetch Featured Tours
  const { data: toursData, isLoading: toursLoading } = useTours({ page: 0, size: 8 });
  const tours = toursData?.content || [];

  // 4. Fetch Recent Reviews
  const { data: recentReviews = [] } = useQuery({
    queryKey: ['recentReviews'],
    queryFn: () => ReviewService.getRecentReviews(),
  });

  // Chỉ hiện đánh giá thật; chưa có thì ẩn cả mục.
  const reviews = recentReviews.slice(0, 3).map(review => ({
    key: review.id,
    rating: review.rating,
    comment: review.comment,
    author: review.fullName || 'Người dùng',
    path: review.tourId ? `/tours/${review.tourSlug || review.tourId}` : null,
  }));

  const handleSearch = () => {
    const { destination, checkIn, checkOut, guests } = search;
    let query = `/tours?dest=${encodeURIComponent(destination)}`;

    if (checkIn && checkOut && new Date(checkOut).getTime() >= new Date(checkIn).getTime()) {
      query += `&checkIn=${checkIn}&checkOut=${checkOut}`;
    }

    if (guests) {
      query += `&guests=${guests}`;
    }

    navigate(query);
  };

  return (
    <div className="home-page">
      <section className="home-search">
        <div className="container">
          <h1>{t('home.searchTitle')}</h1>
          <p>{t('home.heroSubtitle')}</p>
          <SearchBar
            values={search}
            destinations={allDestinations}
            onChange={changes => setSearch(current => ({ ...current, ...changes }))}
            onSubmit={handleSearch}
          />
        </div>
      </section>

      <section className="home-section">
        <div className="container">
          <h2 className="section-title">{t('home.popularDestinations')}</h2>
          <p className="section-subtitle">{t('home.exploreDestinations')}</p>

          {popularDestinations.length > 0 ? (
            <div className="home-destinations">
              {popularDestinations.map(dest => (
                <button
                  key={dest.name}
                  type="button"
                  className="home-destination"
                  onClick={() => navigate(`/tours?dest=${encodeURIComponent(dest.name)}`)}
                >
                  <img
                    src={dest.image || FALLBACK_DESTINATION_IMAGE}
                    alt=""
                    loading="lazy"
                    onError={(e) => {
                      e.currentTarget.onerror = null;
                      e.currentTarget.src = FALLBACK_DESTINATION_IMAGE;
                    }}
                  />
                  <strong>{dest.name}</strong>
                  <span>{t('home.toursCount', { count: dest.count })}</span>
                </button>
              ))}
            </div>
          ) : (
            <p className="home-empty">{t('home.noDestinations')}</p>
          )}
        </div>
      </section>

      <section className="home-section">
        <div className="container">
          <h2 className="section-title">{t('home.featuredTours')}</h2>
          <p className="section-subtitle">{t('home.handpickedTours')}</p>

          {toursLoading ? (
            <div className="home-tours">
              {[1, 2, 3, 4].map(n => <div key={n} className="home-skeleton"></div>)}
            </div>
          ) : tours.length > 0 ? (
            <div className="home-tours">
              {tours.map(tour => <TourCard key={tour.id} tour={tour} />)}
            </div>
          ) : (
            <p className="home-empty">{t('home.noFeaturedTours')}</p>
          )}

          <div className="home-more">
            <button type="button" className="btn btn-outline" onClick={() => navigate('/tours')}>
              {t('home.viewAllTours')}
            </button>
          </div>
        </div>
      </section>

      {reviews.length > 0 && (
        <section className="home-section home-section--tinted">
          <div className="container">
            <h2 className="section-title">{t('home.testimonials')}</h2>
            <p className="section-subtitle">{t('home.realExperiences')}</p>

            <div className="home-reviews">
              {reviews.map(review => (
                <article
                  key={review.key}
                  className={`home-review ${review.path ? 'is-link' : ''}`}
                  onClick={() => review.path && navigate(review.path)}
                >
                  <Stars rating={review.rating} />
                  <p>"{review.comment}"</p>
                  <strong>{review.author}</strong>
                </article>
              ))}
            </div>
          </div>
        </section>
      )}
    </div>
  );
};

export default Home;
