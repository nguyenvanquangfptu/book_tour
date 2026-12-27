import React, { useState, useEffect } from 'react';
import { FaCheckCircle, FaEye, FaMapMarkerAlt, FaCalendarAlt, FaUsers, FaUser, FaPhone, FaEnvelope, FaStickyNote, FaMoneyBillWave, FaMap, FaFileInvoiceDollar, FaIdCard } from 'react-icons/fa';
import axios from 'axios';
import api from '../../api/axiosConfig';
import Swal from 'sweetalert2';
import { formatPrice } from '../../utils/formatPrice';
import { formatTrip } from '../../utils/formatDate';

interface Booking {
  id: number;
  userId: number;
  tourId: number;
  tourTitle: string;
  customerName: string;
  numberOfPeople: number;
  totalPrice: number;
  status: string;
  bookingDate: string;
  travelDate?: string;
  returnDate?: string;
}

const BookingManagement: React.FC = () => {
  const [bookings, setBookings] = useState<Booking[]>([]);
  const [selectedBooking, setSelectedBooking] = useState<any>(null);
  const [loading, setLoading] = useState(true);
  const [filterStatus, setFilterStatus] = useState<string>('ALL');
  const [currentPage, setCurrentPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const pageSize = 15;

  const fetchBookings = async () => {
    try {
      setLoading(true);
      // Lọc trạng thái ở server, trước khi cắt trang. Lọc trên 15 dòng đã tải
      // về thì chọn "Đã thanh toán" chỉ còn những đơn PAID lọt vào trang hiện
      // tại, các trang khác báo "Chưa có đơn hàng nào" dù có đơn thật.
      const statusParam = filterStatus === 'ALL' ? '' : `&status=${filterStatus}`;
      const response: any = await api.get(`/bookings?page=${currentPage}&size=${pageSize}${statusParam}`);
      if (response.data && response.data.content) {
        setBookings(response.data.content);
        setTotalPages(response.data.totalPages);
      } else if (response.data) {
        setBookings(response.data);
      } else if (Array.isArray(response)) {
        setBookings(response);
      }
    } catch (error) {
      console.error('Failed to fetch bookings', error);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchBookings();
  }, [currentPage, filterStatus]);

  const handleConfirm = async (id: number) => {
    const result = await Swal.fire({
      title: 'Xác nhận duyệt đơn hàng?',
      text: "Bạn có chắc chắn muốn duyệt đơn hàng này không?",
      icon: 'question',
      showCancelButton: true,
      confirmButtonColor: '#16a34a',
      cancelButtonColor: '#d33',
      confirmButtonText: 'Duyệt',
      cancelButtonText: 'Hủy'
    });

    if (result.isConfirmed) {
      try {
        await api.put(`/bookings/${id}/confirm`);
        fetchBookings();
        Swal.fire('Thành công', 'Đơn hàng đã được duyệt', 'success');
      } catch (error) {
        console.error('Failed to confirm booking', error);
        // Server nói rõ vì sao không duyệt được (ví dụ đơn đã thanh toán).
        const serverMessage = axios.isAxiosError(error) ? error.response?.data?.message : undefined;
        Swal.fire({
          icon: 'error',
          title: 'Lỗi',
          text: serverMessage || 'Có lỗi xảy ra khi xác nhận đơn hàng.',
          confirmButtonColor: 'var(--primary)'
        });
      }
    }
  };

  const getStatusBadge = (status: string) => {
    const labels: Record<string, string> = { PENDING: 'Chờ Duyệt', CONFIRMED: 'Đã Xác Nhận', PAID: 'Đã Thanh Toán', CANCELLED: 'Đã Hủy' };
    return <span className={`status status--${status}`}>{labels[status] ?? status}</span>;
  };

  return (
    <div className="admin-panel">
      <div className="admin-header">
        <h2>Quản lý Đơn Đặt Tour</h2>
        <div style={{ display: 'flex', gap: '10px', alignItems: 'center' }}>
          <label style={{ fontWeight: 'bold' }}>Lọc theo trạng thái:</label>
          <select 
            value={filterStatus} 
            onChange={(e) => { setFilterStatus(e.target.value); setCurrentPage(0); }}
            className="modern-input admin-select"
          >
            <option value="ALL">Tất cả</option>
            <option value="PENDING">Chờ duyệt</option>
            <option value="CONFIRMED">Đã xác nhận</option>
            <option value="PAID">Đã thanh toán</option>
            <option value="CANCELLED">Đã hủy</option>
          </select>
        </div>
      </div>

      {loading ? (
        <p>Đang tải dữ liệu...</p>
      ) : (
        <div className="admin-table-container">
        <table className="admin-table admin-table--bookings">
          <thead>
            <tr>
              <th>Mã Đơn</th>
              <th>Ngày Đặt</th>
              <th>Ngày Đi</th>
              <th>Khách Hàng</th>
              <th>Tour</th>
              <th>Số Lượng</th>
              <th>Tổng Tiền</th>
              <th>Trạng Thái</th>
              <th>Hành Động</th>
            </tr>
          </thead>
          <tbody>
            {bookings.length > 0 ? bookings.map(b => (
              <tr key={b.id}>
                <td>#{b.id}</td>
                <td>{new Date(b.bookingDate).toLocaleDateString('vi-VN')}</td>
                <td>{b.travelDate ? new Date(b.travelDate).toLocaleDateString('vi-VN') : 'N/A'}</td>
                <td>{b.customerName || `User #${b.userId}`}</td>
                <td>{b.tourTitle || `Tour #${b.tourId}`}</td>
                <td>{b.numberOfPeople}</td>
                <td>{formatPrice(b.totalPrice)}</td>
                <td>{getStatusBadge(b.status)}</td>
                <td>
                  <div className="action-btns">
                    <button type="button" className="btn-edit" onClick={() => setSelectedBooking(b)}>
                      <FaEye /> Chi tiết
                    </button>
                    {b.status === 'PENDING' && (
                      <button type="button" className="btn btn-primary btn-sm" onClick={() => handleConfirm(b.id)}>
                        <FaCheckCircle /> Duyệt
                      </button>
                    )}
                  </div>
                </td>
              </tr>
            )) : (
              <tr>
                <td colSpan={9} style={{ textAlign: 'center' }}>Chưa có đơn hàng nào</td>
              </tr>
            )}
          </tbody>
        </table>
        </div>
      )}
      
      {/* Pagination Controls */}
      {!loading && totalPages > 1 && (
        <div style={{ display: 'flex', justifyContent: 'center', marginTop: '20px', gap: '5px' }}>
          <button 
            disabled={currentPage === 0} 
            onClick={() => setCurrentPage(prev => Math.max(0, prev - 1))}
            style={{ padding: '8px 16px', borderRadius: '4px', border: '1px solid #ccc', background: currentPage === 0 ? 'var(--surface-dim)' : '#fff', cursor: currentPage === 0 ? 'not-allowed' : 'pointer' }}
          >
            Trước
          </button>
          
          {[...Array(totalPages)].map((_, idx) => (
            <button 
              key={idx}
              onClick={() => setCurrentPage(idx)}
              style={{ 
                padding: '8px 16px', 
                borderRadius: '4px', 
                border: '1px solid #ccc', 
                background: currentPage === idx ? 'var(--primary)' : '#fff',
                color: currentPage === idx ? '#fff' : '#333',
                cursor: 'pointer' 
              }}
            >
              {idx + 1}
            </button>
          ))}

          <button 
            disabled={currentPage === totalPages - 1} 
            onClick={() => setCurrentPage(prev => Math.min(totalPages - 1, prev + 1))}
            style={{ padding: '8px 16px', borderRadius: '4px', border: '1px solid #ccc', background: currentPage === totalPages - 1 ? 'var(--surface-dim)' : '#fff', cursor: currentPage === totalPages - 1 ? 'not-allowed' : 'pointer' }}
          >
            Sau
          </button>
        </div>
      )}

      {/* Booking Details Modal */}
      {selectedBooking && (
        <div style={{ position: 'fixed', inset: 0, background: 'rgba(0,0,0,0.5)', display: 'flex', justifyContent: 'center', alignItems: 'center', zIndex: 1000, padding: '20px' }} onClick={() => setSelectedBooking(null)}>
          <div style={{ background: 'var(--surface-dim)', borderRadius: '12px', width: '100%', maxWidth: '650px', position: 'relative', boxShadow: '0 25px 50px -12px rgba(0, 0, 0, 0.25)', overflow: 'hidden', display: 'flex', flexDirection: 'column', maxHeight: '90vh' }} onClick={e => e.stopPropagation()}>
            {/* Header */}
            <div style={{ background: 'var(--primary)', padding: '25px 30px', position: 'relative' }}>
              <button onClick={() => setSelectedBooking(null)} style={{ position: 'absolute', top: '20px', right: '20px', background: 'rgba(255,255,255,0.1)', border: 'none', width: '32px', height: '32px', borderRadius: '50%', display: 'flex', alignItems: 'center', justifyContent: 'center', cursor: 'pointer', color: '#fff', transition: 'all 0.2s' }} onMouseOver={e => e.currentTarget.style.background = 'rgba(255,255,255,0.2)'} onMouseOut={e => e.currentTarget.style.background = 'rgba(255,255,255,0.1)'}>&times;</button>
              <div style={{ display: 'flex', alignItems: 'center', gap: '15px' }}>
                <div style={{ background: 'rgba(255,255,255,0.15)', padding: '12px', borderRadius: '12px', color: '#7dd3a8' }}>
                  <FaFileInvoiceDollar size={24} />
                </div>
                <div>
                  <h2 style={{ color: '#fff', margin: 0, fontSize: '1.5rem', fontWeight: '700' }}>Chi Tiết Đơn Hàng #{selectedBooking.id}</h2>
                  <p style={{ color: '#d6eadf', margin: '5px 0 0 0', fontSize: '0.9rem' }}>Đặt lúc: {new Date(selectedBooking.bookingDate).toLocaleString('vi-VN')}</p>
                </div>
              </div>
            </div>
            
            {/* Body */}
            <div style={{ padding: '30px', overflowY: 'auto' }}>
              
              {/* Tour Info Card */}
              <div style={{ background: '#fff', borderRadius: '12px', padding: '20px', boxShadow: '0 4px 6px -1px rgba(0,0,0,0.05), 0 2px 4px -1px rgba(0,0,0,0.03)', marginBottom: '20px', border: '1px solid var(--border-color)' }}>
                <h3 style={{ margin: '0 0 15px 0', color: 'var(--text-primary)', fontSize: '1.1rem', display: 'flex', alignItems: 'center', gap: '8px', borderBottom: '1px solid var(--surface-dim)', paddingBottom: '10px' }}>
                  <FaMap color="var(--primary)" /> Thông tin chuyến đi
                </h3>
                
                <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '15px' }}>
                  <div style={{ display: 'flex', alignItems: 'flex-start', gap: '10px' }}>
                    <div style={{ color: 'var(--text-muted)', marginTop: '3px' }}><FaMapMarkerAlt /></div>
                    <div>
                      <div style={{ fontSize: '0.85rem', color: 'var(--text-muted)', marginBottom: '2px' }}>Tên Tour</div>
                      <div style={{ color: 'var(--text-primary)', fontWeight: '600' }}>{selectedBooking.tourTitle || 'Đang cập nhật'}</div>
                    </div>
                  </div>
                  <div style={{ display: 'flex', alignItems: 'flex-start', gap: '10px' }}>
                    <div style={{ color: 'var(--text-muted)', marginTop: '3px' }}><FaMapMarkerAlt /></div>
                    <div>
                      <div style={{ fontSize: '0.85rem', color: 'var(--text-muted)', marginBottom: '2px' }}>Địa điểm</div>
                      <div style={{ color: 'var(--text-primary)', fontWeight: '500' }}>{selectedBooking.destination || 'Đang cập nhật'}</div>
                    </div>
                  </div>
                  <div style={{ display: 'flex', alignItems: 'flex-start', gap: '10px' }}>
                    <div style={{ color: 'var(--text-muted)', marginTop: '3px' }}><FaCalendarAlt /></div>
                    <div>
                      <div style={{ fontSize: '0.85rem', color: 'var(--text-muted)', marginBottom: '2px' }}>Ngày đi → về</div>
                      <div style={{ color: 'var(--text-primary)', fontWeight: '500' }}>{selectedBooking.travelDate ? formatTrip(selectedBooking.travelDate, selectedBooking.returnDate) : 'N/A'}</div>
                    </div>
                  </div>
                  <div style={{ display: 'flex', alignItems: 'flex-start', gap: '10px' }}>
                    <div style={{ color: 'var(--text-muted)', marginTop: '3px' }}><FaUsers /></div>
                    <div>
                      <div style={{ fontSize: '0.85rem', color: 'var(--text-muted)', marginBottom: '2px' }}>Số hành khách</div>
                      <div style={{ color: 'var(--text-primary)', fontWeight: '500' }}>{selectedBooking.numberOfPeople} người</div>
                    </div>
                  </div>
                </div>
              </div>

              {/* Customer Info Card */}
              <div style={{ background: '#fff', borderRadius: '12px', padding: '20px', boxShadow: '0 4px 6px -1px rgba(0,0,0,0.05), 0 2px 4px -1px rgba(0,0,0,0.03)', marginBottom: '20px', border: '1px solid var(--border-color)' }}>
                <h3 style={{ margin: '0 0 15px 0', color: 'var(--text-primary)', fontSize: '1.1rem', display: 'flex', alignItems: 'center', gap: '8px', borderBottom: '1px solid var(--surface-dim)', paddingBottom: '10px' }}>
                  <FaIdCard color="var(--primary)" /> Thông tin khách hàng liên hệ
                </h3>
                
                <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '15px' }}>
                  <div style={{ display: 'flex', alignItems: 'flex-start', gap: '10px' }}>
                    <div style={{ color: 'var(--text-muted)', marginTop: '3px' }}><FaUser /></div>
                    <div>
                      <div style={{ fontSize: '0.85rem', color: 'var(--text-muted)', marginBottom: '2px' }}>Họ và tên</div>
                      <div style={{ color: 'var(--text-primary)', fontWeight: '500' }}>{selectedBooking.customerName || `User #${selectedBooking.userId}`}</div>
                    </div>
                  </div>
                  <div style={{ display: 'flex', alignItems: 'flex-start', gap: '10px' }}>
                    <div style={{ color: 'var(--text-muted)', marginTop: '3px' }}><FaPhone /></div>
                    <div>
                      <div style={{ fontSize: '0.85rem', color: 'var(--text-muted)', marginBottom: '2px' }}>Số điện thoại</div>
                      <div style={{ color: 'var(--text-primary)', fontWeight: '500' }}>{selectedBooking.customerPhone || 'Không cung cấp'}</div>
                    </div>
                  </div>
                  <div style={{ display: 'flex', alignItems: 'flex-start', gap: '10px', gridColumn: '1 / -1' }}>
                    <div style={{ color: 'var(--text-muted)', marginTop: '3px' }}><FaEnvelope /></div>
                    <div>
                      <div style={{ fontSize: '0.85rem', color: 'var(--text-muted)', marginBottom: '2px' }}>Email</div>
                      <div style={{ color: 'var(--text-primary)', fontWeight: '500' }}>{selectedBooking.customerEmail || 'Không cung cấp'}</div>
                    </div>
                  </div>
                  {selectedBooking.note && (
                    <div style={{ display: 'flex', alignItems: 'flex-start', gap: '10px', gridColumn: '1 / -1', background: 'var(--surface-dim)', padding: '10px', borderRadius: '8px' }}>
                      <div style={{ color: 'var(--text-muted)', marginTop: '3px' }}><FaStickyNote /></div>
                      <div>
                        <div style={{ fontSize: '0.85rem', color: 'var(--text-muted)', marginBottom: '2px' }}>Ghi chú</div>
                        <div style={{ color: 'var(--text-secondary)', fontStyle: 'italic', fontSize: '0.95rem' }}>"{selectedBooking.note}"</div>
                      </div>
                    </div>
                  )}
                </div>
              </div>
              
              {/* Payment Summary Card */}
              <div style={{ background: 'var(--primary-tint)', borderRadius: '12px', padding: '20px', border: '1px solid #b9dfcb' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '15px' }}>
                  <span style={{ color: 'var(--text-primary)', fontWeight: '600', display: 'flex', alignItems: 'center', gap: '8px' }}>
                    <FaCheckCircle /> Trạng thái đơn hàng:
                  </span>
                  {/* Dùng chung huy hiệu với bảng: trước đây chỗ này chỉ phân biệt
                      PENDING và CONFIRMED, mọi trạng thái khác - kể cả PAID - đều
                      tô đỏ như đơn đã hủy. */}
                  {getStatusBadge(selectedBooking.status)}
                </div>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', borderTop: '1px dashed #b9dfcb', paddingTop: '15px' }}>
                  <span style={{ color: 'var(--text-primary)', fontWeight: '700', fontSize: '1.2rem', display: 'flex', alignItems: 'center', gap: '8px' }}>
                    <FaMoneyBillWave /> Tổng thanh toán:
                  </span>
                  <span style={{ color: 'var(--text-primary)', fontWeight: '800', fontSize: '1.5rem', textShadow: '0 1px 1px rgba(0,0,0,0.05)' }}>
                    {formatPrice(selectedBooking.totalPrice)}
                  </span>
                </div>
              </div>

            </div>
            
            {/* Footer */}
            <div style={{ padding: '20px 30px', background: '#fff', borderTop: '1px solid var(--border-color)', display: 'flex', gap: '15px', justifyContent: 'flex-end', borderBottomLeftRadius: '16px', borderBottomRightRadius: '16px' }}>
              <button 
                onClick={() => setSelectedBooking(null)} 
                style={{ background: 'var(--primary)', color: '#fff', border: 'none', padding: '10px 25px', borderRadius: '8px', fontWeight: '600', cursor: 'pointer', boxShadow: '0 4px 6px -1px rgba(20, 108, 67, 0.4)', transition: 'all 0.2s' }}
                onMouseOver={e => e.currentTarget.style.transform = 'translateY(-2px)'}
                onMouseOut={e => e.currentTarget.style.transform = 'translateY(0)'}
              >
                Đóng
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

export default BookingManagement;
