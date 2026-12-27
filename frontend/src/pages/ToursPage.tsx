import React, { useState, useEffect } from 'react';
import { useLocation } from 'react-router-dom';
import { FaSlidersH } from 'react-icons/fa';
import TourCard from '../components/TourCard';
import SearchBar from '../components/SearchBar';
import TourFilters, { type PriceRange } from '../components/TourFilters';
import { useTourOptions } from '../hooks/useTourOptions';
import { useTours } from '../hooks/useTours';
import { useTranslation } from 'react-i18next';
import '../styles/toursPage.css';

const ToursPage: React.FC = () => {
  const { t } = useTranslation();
  const location = useLocation();
  const searchParams = new URLSearchParams(location.search);
  const initialDest = searchParams.get('dest') || '';
  const initialKeyword = searchParams.get('keyword') || '';
  const initialGuests = searchParams.get('guests') ? Number(searchParams.get('guests')) : undefined;

  // Filter States
  const [keyword, setKeyword] = useState(initialKeyword);
  const [destination, setDestination] = useState(initialDest);
  const [destInputValue, setDestInputValue] = useState(initialDest);
  const [durationDays, setDurationDays] = useState<number | undefined>(undefined);
  const [guestsQuery, setGuestsQuery] = useState<number | undefined>(initialGuests);
  // Không còn trần giá: trước đây maxPrice=10.000.000 luôn được gửi đi mà trang
  // không có ô nào để chỉnh, nên tour đắt hơn mức đó không bao giờ hiện ra.
  const [page, setPage] = useState(0);
  const [sortOption, setSortOption] = useState('id_ASC');

  // Thanh tìm kiếm ở trang chủ và navbar gửi ngày qua ?checkIn=&checkOut=.
  // Trước đây trang này không đọc hai tham số đó (chỉ đọc durationDays, thứ
  // không ai gửi), nên ngày khách vừa chọn biến mất khi sang trang.
  const [checkIn, setCheckIn] = useState(searchParams.get('checkIn') || '');
  const [checkOut, setCheckOut] = useState(searchParams.get('checkOut') || '');
  const [guests, setGuests] = useState(searchParams.get('guests') || '2');
  
  const [selectedTypes, setSelectedTypes] = useState<string[]>([]);
  const [selectedTransports, setSelectedTransports] = useState<string[]>([]);
  const [price, setPrice] = useState<PriceRange>({});
  const [showFilters, setShowFilters] = useState(false);

  // 1. Fetch Tour Options
  const { data: optionsData } = useTourOptions();
  const allDestinations = optionsData?.destinations || [];

  // 2. Fetch Tours
  const [sortBy, sortDir] = sortOption.split('_');
  const { data: toursResponse, isLoading: loading, isError, refetch } = useTours({
    page,
    size: 9,
    keyword,
    destination,
    durationDays,
    guests: guestsQuery,
    tourType: selectedTypes.join(','),
    transport: selectedTransports.join(','),
    minPrice: price.min,
    maxPrice: price.max,
    sortBy,
    sortDir,
  });

  const tours = toursResponse?.content || [];
  const totalPages = toursResponse?.totalPages || 0;
  // Tổng số tour khớp điều kiện, không phải số tour của trang đang xem.
  const totalTours = toursResponse?.totalElements ?? tours.length;
  const activeFilters = selectedTypes.length + selectedTransports.length + (price.min !== undefined || price.max !== undefined ? 1 : 0);

  // Handle URL changes from Home page search or Navbar search
  useEffect(() => {
    const params = new URLSearchParams(location.search);
    const kw = params.get('keyword');
    const dest = params.get('dest');
    const inDate = params.get('checkIn');
    const outDate = params.get('checkOut');
    const gst = params.get('guests');

    let updated = false;
    
    if (kw !== null && kw !== keyword) {
      setKeyword(kw);
      updated = true;
    }
    
    if (dest !== null && dest !== destination) {
      setDestination(dest);
      setDestInputValue(dest);
      updated = true;
    }
    
    // Tìm từ navbar khi đang đứng ở trang này: URL đổi nhưng component không
    // mount lại, nên phải tự nhận ngày mới. durationDays tự tính lại ở effect dưới.
    if (inDate !== null && inDate !== checkIn) {
      setCheckIn(inDate);
      updated = true;
    }

    if (outDate !== null && outDate !== checkOut) {
      setCheckOut(outDate);
      updated = true;
    }
    
    if (gst !== null && Number(gst) !== guestsQuery) {
      setGuestsQuery(Number(gst));
      setGuests(gst);
      updated = true;
    }
    
    if (updated) {
      setPage(0);
    }
  }, [location.search]);

  // Auto-update search when dates or guests change
  useEffect(() => {
    let newDuration: number | undefined = undefined;
    if (checkIn && checkOut) {
      const diffTime = new Date(checkOut).getTime() - new Date(checkIn).getTime();
      if (diffTime >= 0) {
        newDuration = Math.ceil(diffTime / (1000 * 60 * 60 * 24)) + 1;
      }
    }
    
    setDurationDays(newDuration);
    setGuestsQuery(Number(guests) || undefined);
    setPage(0);
  }, [checkIn, checkOut, guests]);


  const clearFilters = () => {
    setKeyword('');
    setDestination('');
    setDestInputValue('');
    setCheckIn('');
    setCheckOut('');
    setGuests('2');
    setDurationDays(undefined);
    setGuestsQuery(undefined);
    setSortOption('id_ASC');
    setSelectedTypes([]);
    setSelectedTransports([]);
    setPrice({});
    setPage(0);
  };

  // Đổi bộ lọc thì quay về trang đầu, nếu không có thể đứng ở trang không tồn tại.
  const applyFilter = <T,>(setter: (value: T) => void) => (value: T) => {
    setter(value);
    setPage(0);
  };

  const goToPage = (next: number) => {
    setPage(next);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };



  return (
    <div className="tours-page">
      <section className="tours-search">
        <div className="container">
          <h1>{t('toursPage.title')}</h1>
          <SearchBar
            values={{ destination: destInputValue, checkIn, checkOut, guests }}
            destinations={allDestinations}
            onChange={(changes) => {
              if (changes.destination !== undefined) setDestInputValue(changes.destination);
              if (changes.checkIn !== undefined) setCheckIn(changes.checkIn);
              if (changes.checkOut !== undefined) setCheckOut(changes.checkOut);
              if (changes.guests !== undefined) setGuests(changes.guests);
            }}
            onPickDestination={applyFilter(setDestination)}
            onSubmit={() => applyFilter(setDestination)(destInputValue)}
          />
        </div>
      </section>

      <div className="container tours-layout">
        <button type="button" className="btn btn-secondary tours-filter-toggle" aria-expanded={showFilters} onClick={() => setShowFilters((open) => !open)}>
          <FaSlidersH aria-hidden="true" /> {t('toursPage.filterSearch')}
          {activeFilters > 0 && <span className="tours-filter-count">{activeFilters}</span>}
        </button>

        <aside className={`tour-filters ${showFilters ? 'is-open' : ''}`}>
          <TourFilters
            tourTypes={optionsData?.tourTypes || []}
            transports={optionsData?.transports || []}
            selectedTypes={selectedTypes}
            selectedTransports={selectedTransports}
            price={price}
            onTypesChange={applyFilter(setSelectedTypes)}
            onTransportsChange={applyFilter(setSelectedTransports)}
            onPriceChange={applyFilter(setPrice)}
            onClear={clearFilters}
          />
        </aside>

        <main className="tours-results">
          <div className="tours-results__header">
            <p>
              <strong>{t('toursPage.showingResults', { count: totalTours })}</strong> {destination ? t('toursPage.inDestination', { dest: destination }) : ''}
            </p>
            <select value={sortOption} onChange={(e) => { setSortOption(e.target.value); setPage(0); }}>
              <option value="id_ASC">{t('toursPage.sortByRecommended')}</option>
              <option value="price_ASC">{t('toursPage.priceLowToHigh')}</option>
              <option value="price_DESC">{t('toursPage.priceHighToLow')}</option>
            </select>
          </div>

          {loading ? (
            <div className="tours-list">
              {[1, 2, 3, 4].map((n) => <div key={n} className="tours-skeleton"></div>)}
            </div>
          ) : isError ? (
            <div className="tours-empty">
              <h3>{t('toursPage.loadError')}</h3>
              <button type="button" className="btn btn-primary" onClick={() => refetch()}>{t('toursPage.retry')}</button>
            </div>
          ) : tours.length > 0 ? (
            <>
              <div className="tours-list">
                {tours.map((tour) => <TourCard key={tour.id} tour={tour} layout="row" />)}
              </div>

              {totalPages > 1 && (
                <nav className="tours-pagination">
                  <button type="button" className="btn btn-outline" disabled={page === 0} onClick={() => goToPage(Math.max(0, page - 1))}>
                    {t('toursPage.previous')}
                  </button>
                  <span>{page + 1} / {totalPages}</span>
                  <button type="button" className="btn btn-outline" disabled={page >= totalPages - 1} onClick={() => goToPage(Math.min(totalPages - 1, page + 1))}>
                    {t('toursPage.next')}
                  </button>
                </nav>
              )}
            </>
          ) : (
            <div className="tours-empty">
              <h3>{t('toursPage.noToursFound')}</h3>
              <button type="button" className="btn btn-primary" onClick={clearFilters}>{t('toursPage.clearAll')}</button>
            </div>
          )}
        </main>
      </div>
    </div>
  );
};

export default ToursPage;
