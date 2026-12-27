import React, { useState } from 'react';
import { useTranslation } from 'react-i18next';
import type { Departure } from '../services/DepartureService';
import { formatDate } from '../utils/formatDate';

interface DeparturePickerProps {
  departures: Departure[];
  value: string;
  onChange: (departureDate: string) => void;
}

const monthOf = (departure: Departure) => departure.departureDate.slice(0, 7);

/** '10/01'. Năm đã có ở dòng "khởi hành gần nhất" và ô chọn tháng. */
const dayAndMonth = (date: string) => formatDate(date).slice(0, 5);

/** Danh sách đoàn khởi hành để khách chọn. Tour chạy nhiều tháng thì lọc theo tháng. */
const DeparturePicker: React.FC<DeparturePickerProps> = ({ departures, value, onChange }) => {
  const { t } = useTranslation();
  const months = Array.from(new Set(departures.map(monthOf)));
  const [chosenMonth, setChosenMonth] = useState('');
  // Mở ở tháng đầu tiên còn chỗ, không phải tháng đầu tiên có đoàn.
  const month = chosenMonth || monthOf(departures.find((d) => d.bookable) ?? departures[0]);

  return (
    <fieldset className="input-group departure-picker">
      <legend className="input-label">{t('tourDetail.departureDate')}</legend>

      {months.length > 1 && (
        <select className="input-field" aria-label={t('tourDetail.departureMonth')} value={month} onChange={(e) => setChosenMonth(e.target.value)}>
          {months.map((m) => (
            <option key={m} value={m}>{t('tourDetail.month', { month: Number(m.slice(5)), year: m.slice(0, 4) })}</option>
          ))}
        </select>
      )}

      <div className="departure-picker__list">
        {departures.filter((d) => monthOf(d) === month).map((departure) => (
          <label key={departure.id} className={`departure-option ${departure.bookable ? '' : 'is-full'}`}>
            <input
              type="radio"
              name="departure"
              value={departure.departureDate}
              checked={value === departure.departureDate}
              disabled={!departure.bookable}
              onChange={() => onChange(departure.departureDate)}
            />
            <span>
              {dayAndMonth(departure.departureDate)}
              {departure.returnDate !== departure.departureDate && ` → ${dayAndMonth(departure.returnDate)}`}
            </span>
            <small className={departure.bookable && departure.availableSlots <= 5 ? 'is-urgent' : ''}>
              {departure.bookable ? t('tourDetail.seatsLeft', { slots: departure.availableSlots }) : t('tourDetail.seatsNone')}
            </small>
          </label>
        ))}
      </div>
    </fieldset>
  );
};

export default DeparturePicker;
