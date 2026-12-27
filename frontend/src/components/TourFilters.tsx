import React, { useState } from 'react';
import { useTranslation } from 'react-i18next';

export interface PriceRange {
  min?: number;
  max?: number;
}

interface TourFiltersProps {
  tourTypes: string[];
  transports: string[];
  selectedTypes: string[];
  selectedTransports: string[];
  price: PriceRange;
  onTypesChange: (types: string[]) => void;
  onTransportsChange: (transports: string[]) => void;
  onPriceChange: (price: PriceRange) => void;
  onClear: () => void;
}

const toggle = (list: string[], value: string) =>
  list.includes(value) ? list.filter((item) => item !== value) : [...list, value];

const toNumber = (value: string) => (value.trim() === '' ? undefined : Math.max(0, Number(value)));

const CheckboxGroup: React.FC<{
  title: string;
  options: string[];
  selected: string[];
  onChange: (selected: string[]) => void;
}> = ({ title, options, selected, onChange }) => {
  if (options.length === 0) return null;
  return (
    <fieldset className="tour-filters__group">
      <legend>{title}</legend>
      {options.map((option) => (
        <label key={option} className="tour-filters__check">
          <input type="checkbox" checked={selected.includes(option)} onChange={() => onChange(toggle(selected, option))} />
          {option}
        </label>
      ))}
    </fieldset>
  );
};

/** Cot loc cua trang tim tour. Backend /tours/search da ho tro san cac tham so nay. */
const TourFilters: React.FC<TourFiltersProps> = ({
  tourTypes,
  transports,
  selectedTypes,
  selectedTransports,
  price,
  onTypesChange,
  onTransportsChange,
  onPriceChange,
  onClear,
}) => {
  const { t } = useTranslation();
  const [min, setMin] = useState('');
  const [max, setMax] = useState('');

  // Đồng bộ lại ô nhập khi giá bị đổi từ bên ngoài (vd bấm "Xóa tất cả").
  const [syncedPrice, setSyncedPrice] = useState(price);
  if (syncedPrice !== price) {
    setSyncedPrice(price);
    setMin(price.min?.toString() ?? '');
    setMax(price.max?.toString() ?? '');
  }

  // Chỉ gửi khi bấm Áp dụng hoặc Enter, không gọi API theo từng phím gõ.
  const applyPrice = (event: React.FormEvent) => {
    event.preventDefault();
    onPriceChange({ min: toNumber(min), max: toNumber(max) });
  };

  return (
    <>
      <div className="tour-filters__header">
        <h2>{t('toursPage.filterSearch')}</h2>
        <button type="button" onClick={onClear}>{t('toursPage.clearAll')}</button>
      </div>

      <form className="tour-filters__group" onSubmit={applyPrice}>
        <p className="tour-filters__label">{t('toursPage.priceRange')}</p>
        <div className="tour-filters__price">
          <input type="number" min="0" aria-label={t('toursPage.priceFrom')} placeholder={t('toursPage.priceFrom')} value={min} onChange={(e) => setMin(e.target.value)} />
          <input type="number" min="0" aria-label={t('toursPage.priceTo')} placeholder={t('toursPage.priceTo')} value={max} onChange={(e) => setMax(e.target.value)} />
        </div>
        <button type="submit" className="btn btn-outline">{t('toursPage.applyFilters')}</button>
      </form>

      <CheckboxGroup title={t('toursPage.tourType')} options={tourTypes} selected={selectedTypes} onChange={onTypesChange} />
      <CheckboxGroup title={t('toursPage.transport')} options={transports} selected={selectedTransports} onChange={onTransportsChange} />
    </>
  );
};

export default TourFilters;
