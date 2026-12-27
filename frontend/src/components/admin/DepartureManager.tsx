import React, { useState } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { FaEdit, FaLock, FaLockOpen, FaTrash } from 'react-icons/fa';
import Swal from 'sweetalert2';
import { DepartureService, type Departure } from '../../services/DepartureService';
import { formatDate } from '../../utils/formatDate';

interface DepartureManagerProps {
  tour: { id: number; title: string; maxPeople?: number | null; durationDays: number };
  onClose: () => void;
}

const WEEKDAYS = [
  ['MONDAY', 'T2'], ['TUESDAY', 'T3'], ['WEDNESDAY', 'T4'], ['THURSDAY', 'T5'],
  ['FRIDAY', 'T6'], ['SATURDAY', 'T7'], ['SUNDAY', 'CN'],
] as const;

const today = () => new Date().toLocaleDateString('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' });

/** Số ngày trong khoảng rơi vào các thứ đã chọn, để admin thấy trước sẽ mở bao nhiêu đoàn. */
const countMatchingDays = (from: string, to: string, weekdays: string[]) => {
  if (!from || !to || to < from) return 0;
  const end = Date.parse(to);
  let count = 0;
  for (let day = Date.parse(from); day <= end; day += 86_400_000) {
    // getUTCDay: Chủ nhật là 0, còn WEEKDAYS bắt đầu từ thứ Hai.
    if (weekdays.includes(WEEKDAYS[(new Date(day).getUTCDay() + 6) % 7][0])) count += 1;
  }
  return count;
};

const statusOf = (departure: Departure) => {
  if (departure.status === 'CLOSED') return { label: 'Đã đóng', className: 'status' };
  if (departure.bookable) return { label: 'Đang nhận khách', className: 'status status--PAID' };
  return { label: departure.availableSlots === 0 ? 'Hết chỗ' : 'Hết hạn đặt', className: 'status status--PENDING' };
};

/** Mở và quản lý các đoàn khởi hành của một tour. Mỗi ngày là một đoàn, sức chứa riêng. */
const DepartureManager: React.FC<DepartureManagerProps> = ({ tour, onClose }) => {
  const queryClient = useQueryClient();
  const queryKey = ['adminDepartures', tour.id];
  const { data: departures = [], isLoading, isError } = useQuery({
    queryKey,
    queryFn: () => DepartureService.getAllDepartures(tour.id),
  });

  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [weekdays, setWeekdays] = useState<string[]>(WEEKDAYS.map(([value]) => value));
  const [capacity, setCapacity] = useState(String(tour.maxPeople ?? ''));
  const [saving, setSaving] = useState(false);
  const matching = countMatchingDays(from, to, weekdays);

  /** Chạy một thao tác, báo kết quả rồi nạp lại danh sách. */
  const run = async (action: () => Promise<string | void>) => {
    setSaving(true);
    try {
      const message = await action();
      if (message) Swal.fire({ icon: 'success', title: 'Thành công', text: message, confirmButtonColor: 'var(--primary)' });
    } catch (error: any) {
      Swal.fire({
        icon: 'error',
        title: 'Lỗi',
        text: error.response?.data?.message || 'Thao tác thất bại. Vui lòng thử lại.',
        confirmButtonColor: 'var(--primary)',
      });
    } finally {
      setSaving(false);
      queryClient.invalidateQueries({ queryKey });
    }
  };

  const handleOpen = (e: React.FormEvent) => {
    e.preventDefault();
    run(() => DepartureService.openDepartures(tour.id, { from, to, weekdays, capacity: Number(capacity) }));
  };

  const toggleWeekday = (value: string) =>
    setWeekdays((prev) => (prev.includes(value) ? prev.filter((day) => day !== value) : [...prev, value]));

  const handleEditCapacity = async (departure: Departure) => {
    const sold = departure.capacity - departure.availableSlots;
    const { value } = await Swal.fire({
      title: `Sức chứa đoàn ${formatDate(departure.departureDate)}`,
      text: `Đã bán ${sold} chỗ.`,
      input: 'number',
      inputValue: departure.capacity,
      inputAttributes: { min: String(Math.max(1, sold)), step: '1' },
      showCancelButton: true,
      confirmButtonText: 'Lưu',
      cancelButtonText: 'Hủy',
      confirmButtonColor: 'var(--primary)',
    });
    if (value) run(() => DepartureService.updateDeparture(tour.id, departure.id, { capacity: Number(value), status: departure.status }));
  };

  const handleToggle = (departure: Departure) =>
    run(() => DepartureService.updateDeparture(tour.id, departure.id, {
      capacity: departure.capacity,
      status: departure.status === 'OPEN' ? 'CLOSED' : 'OPEN',
    }));

  const handleDelete = async (departure: Departure) => {
    const result = await Swal.fire({
      title: 'Xóa đoàn khởi hành?',
      text: `Đoàn ngày ${formatDate(departure.departureDate)} sẽ bị xóa khỏi lịch.`,
      icon: 'warning',
      showCancelButton: true,
      confirmButtonText: 'Xóa',
      cancelButtonText: 'Hủy',
      confirmButtonColor: '#ef4444',
    });
    if (result.isConfirmed) run(() => DepartureService.deleteDeparture(tour.id, departure.id));
  };

  return (
    <div className="modal-overlay">
      <div className="modal-content departure-manager" role="dialog" aria-modal="true" aria-labelledby="departure-manager-title">
        <h3 id="departure-manager-title">Lịch khởi hành: {tour.title}</h3>

        <form className="departure-manager__form" onSubmit={handleOpen}>
          <div className="departure-manager__fields">
            <label>
              Từ ngày
              <input type="date" className="modern-input" min={today()} value={from} onChange={(e) => setFrom(e.target.value)} required />
            </label>
            <label>
              Đến ngày
              <input type="date" className="modern-input" min={from || today()} value={to} onChange={(e) => setTo(e.target.value)} required />
            </label>
            <label>
              Sức chứa mỗi đoàn
              <input type="number" className="modern-input" min="1" value={capacity} onChange={(e) => setCapacity(e.target.value)} required />
            </label>
          </div>
          <fieldset className="departure-manager__weekdays">
            <legend>Khởi hành vào các thứ</legend>
            {WEEKDAYS.map(([value, label]) => (
              <label key={value}>
                <input type="checkbox" checked={weekdays.includes(value)} onChange={() => toggleWeekday(value)} /> {label}
              </label>
            ))}
          </fieldset>
          <button type="submit" className="btn btn-primary" disabled={saving || matching === 0}>
            {matching > 0 ? `Mở ${matching} ngày khởi hành` : 'Mở lịch khởi hành'}
          </button>
          <p className="departure-manager__hint">
            Mỗi ngày là một đoàn riêng, {tour.durationDays > 1 ? `đi ${tour.durationDays} ngày` : 'về trong ngày'}. Ngày đã có đoàn sẽ được giữ nguyên.
            Khách đặt được muộn nhất 3 ngày trước ngày đi.
          </p>
        </form>

        {isLoading ? (
          <p className="empty-state">Đang tải lịch khởi hành...</p>
        ) : isError ? (
          <p className="empty-state">Không tải được lịch khởi hành. Vui lòng thử lại.</p>
        ) : departures.length === 0 ? (
          <p className="empty-state">Chưa mở ngày nào nên khách chưa đặt được tour này.</p>
        ) : (
          <div className="admin-table-container departure-manager__table">
            <table className="modern-table">
              <thead>
                <tr><th>Ngày đi</th><th>Ngày về</th><th>Đã bán</th><th>Trạng thái</th><th></th></tr>
              </thead>
              <tbody>
                {departures.map((departure) => {
                  const status = statusOf(departure);
                  const toggleLabel = departure.status === 'OPEN' ? 'Đóng đoàn' : 'Mở lại đoàn';
                  return (
                    <tr key={departure.id}>
                      <td><strong>{formatDate(departure.departureDate)}</strong></td>
                      <td>{formatDate(departure.returnDate)}</td>
                      <td>{departure.capacity - departure.availableSlots} / {departure.capacity}</td>
                      <td><span className={status.className}>{status.label}</span></td>
                      <td>
                        <div className="departure-manager__actions">
                          <button type="button" className="action-btn btn-edit-modern" title="Sửa sức chứa" aria-label="Sửa sức chứa" disabled={saving} onClick={() => handleEditCapacity(departure)}>
                            <FaEdit />
                          </button>
                          <button type="button" className="action-btn btn-edit-modern" title={toggleLabel} aria-label={toggleLabel} disabled={saving} onClick={() => handleToggle(departure)}>
                            {departure.status === 'OPEN' ? <FaLock /> : <FaLockOpen />}
                          </button>
                          <button type="button" className="action-btn btn-delete-modern" title="Xóa đoàn" aria-label="Xóa đoàn" disabled={saving} onClick={() => handleDelete(departure)}>
                            <FaTrash />
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}

        <div className="modal-actions">
          <button type="button" className="btn btn-secondary" onClick={onClose}>Đóng</button>
        </div>
      </div>
    </div>
  );
};

export default DepartureManager;
