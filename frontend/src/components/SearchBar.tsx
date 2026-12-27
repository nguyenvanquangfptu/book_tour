import React, { useState } from 'react';
import { FaCalendarAlt, FaMapMarkerAlt, FaSearch, FaUserFriends } from 'react-icons/fa';
import { useTranslation } from 'react-i18next';

export interface SearchValues {
  destination: string;
  checkIn: string;
  checkOut: string;
  guests: string;
}

interface SearchBarProps {
  values: SearchValues;
  destinations: string[];
  onChange: (changes: Partial<SearchValues>) => void;
  onSubmit: () => void;
  /** Goi khi nguoi dung chon mot diem den trong danh sach goi y. */
  onPickDestination?: (destination: string) => void;
}

/** Thanh tim kiem dung chung cho trang chu va trang tim tour. */
const SearchBar: React.FC<SearchBarProps> = ({ values, destinations, onChange, onSubmit, onPickDestination }) => {
  const { t } = useTranslation();
  const [showSuggestions, setShowSuggestions] = useState(false);
  const today = new Date().toISOString().split('T')[0];

  // Ô đang chứa đúng một điểm đến thì vẫn hiện cả danh sách để đổi cho nhanh.
  const suggestions = destinations.filter(
    (name) =>
      values.destination === '' ||
      destinations.includes(values.destination) ||
      name.toLowerCase().includes(values.destination.toLowerCase()),
  );

  const handleSubmit = (event: React.FormEvent) => {
    event.preventDefault();
    setShowSuggestions(false);
    onSubmit();
  };

  const pick = (name: string) => {
    onChange({ destination: name });
    onPickDestination?.(name);
    setShowSuggestions(false);
  };

  return (
    <form className="trip-search" onSubmit={handleSubmit}>
      <label className="trip-search__field trip-search__field--wide">
        <span><FaMapMarkerAlt aria-hidden="true" /> {t('searchBar.where')}</span>
        <input
          type="text"
          autoComplete="off"
          placeholder={t('searchBar.searchDestinations')}
          value={values.destination}
          onChange={(e) => {
            onChange({ destination: e.target.value });
            setShowSuggestions(true);
          }}
          onFocus={(e) => {
            e.target.select();
            setShowSuggestions(true);
          }}
          onBlur={() => setShowSuggestions(false)}
        />
        {showSuggestions && suggestions.length > 0 && (
          <ul className="trip-search__suggestions">
            {suggestions.map((name) => (
              <li key={name}>
                {/* onMouseDown + preventDefault: chọn xong trước khi ô nhập mất focus. */}
                <button
                  type="button"
                  onMouseDown={(e) => {
                    e.preventDefault();
                    pick(name);
                  }}
                >
                  <FaMapMarkerAlt aria-hidden="true" /> {name}
                </button>
              </li>
            ))}
          </ul>
        )}
      </label>

      <label className="trip-search__field">
        <span><FaCalendarAlt aria-hidden="true" /> {t('searchBar.departure')}</span>
        <input type="date" min={today} value={values.checkIn} onChange={(e) => onChange({ checkIn: e.target.value })} />
      </label>

      <label className="trip-search__field">
        <span><FaCalendarAlt aria-hidden="true" /> {t('searchBar.return')}</span>
        <input type="date" min={values.checkIn || today} value={values.checkOut} onChange={(e) => onChange({ checkOut: e.target.value })} />
      </label>

      <label className="trip-search__field trip-search__field--narrow">
        <span><FaUserFriends aria-hidden="true" /> {t('searchBar.guests')}</span>
        <input type="number" min="1" placeholder={t('searchBar.anyGuests')} value={values.guests} onChange={(e) => onChange({ guests: e.target.value })} />
      </label>

      <button type="submit" className="trip-search__submit">
        <FaSearch aria-hidden="true" /> {t('home.search')}
      </button>
    </form>
  );
};

export default SearchBar;
