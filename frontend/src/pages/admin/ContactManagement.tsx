import React, { useState } from 'react';
import { FaCheckCircle, FaEye, FaReply, FaSearch, FaUndo } from 'react-icons/fa';
import axios from 'axios';
import Swal from 'sweetalert2';
import { useQueryClient } from '@tanstack/react-query';
import { ContactService, type ContactMessage, type ContactStatus } from '../../services/ContactService';
import { CONTACT_MESSAGES_KEY, useContactMessages } from '../../hooks/useContactMessages';
import { formatDateTime } from '../../utils/formatDate';

const STATUS_LABELS: Record<ContactStatus, string> = { NEW: 'Chưa xử lý', RESOLVED: 'Đã xử lý' };

/** Mở sẵn thư mới tới khách trong ứng dụng email của máy. Web không tự gửi thư này. */
const replyLink = (message: ContactMessage) =>
  `mailto:${encodeURIComponent(message.email)}?subject=${encodeURIComponent(`Re: ${message.subject}`)}`;

const ContactManagement: React.FC = () => {
  const queryClient = useQueryClient();
  const { data: messages = [], isLoading, isError, refetch } = useContactMessages();
  const [filter, setFilter] = useState<ContactStatus | 'ALL'>('NEW');
  const [keyword, setKeyword] = useState('');
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [saving, setSaving] = useState(false);

  const selected = messages.find(m => m.id === selectedId);
  const needle = keyword.trim().toLowerCase();
  const visible = messages.filter(m =>
    (filter === 'ALL' || m.status === filter) &&
    (!needle || [m.fullName, m.email, m.subject].some(text => text.toLowerCase().includes(needle))));

  const handleToggle = async (message: ContactMessage) => {
    try {
      setSaving(true);
      await ContactService.updateStatus(message.id, message.status === 'NEW' ? 'RESOLVED' : 'NEW');
      await queryClient.invalidateQueries({ queryKey: CONTACT_MESSAGES_KEY });
      setSelectedId(null);
    } catch (error) {
      const serverMessage = axios.isAxiosError(error) ? error.response?.data?.message : undefined;
      Swal.fire({ icon: 'error', title: 'Lỗi', text: serverMessage || 'Không cập nhật được tin nhắn.', confirmButtonColor: 'var(--primary)' });
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="admin-panel">
      <div className="admin-header">
        <div>
          <h2>Tin nhắn liên hệ</h2>
          <p>Tin nhắn khách gửi từ trang Liên hệ, mới nhất ở trên.</p>
        </div>
      </div>

      <div className="admin-tabs">
        {([
          ['NEW', STATUS_LABELS.NEW, messages.filter(m => m.status === 'NEW').length],
          ['RESOLVED', STATUS_LABELS.RESOLVED, messages.filter(m => m.status === 'RESOLVED').length],
          ['ALL', 'Tất cả', messages.length],
        ] as const).map(([value, label, count]) => (
          <button key={value} type="button" className={filter === value ? 'is-active' : ''} aria-pressed={filter === value} onClick={() => setFilter(value)}>
            {label} ({count})
          </button>
        ))}
      </div>

      <div className="contact-search">
        <FaSearch aria-hidden="true" />
        <input type="search" className="modern-input" placeholder="Tìm theo tên, email hoặc chủ đề" aria-label="Tìm tin nhắn" value={keyword} onChange={e => setKeyword(e.target.value)} />
      </div>

      {isLoading ? (
        <p>Đang tải dữ liệu...</p>
      ) : isError ? (
        <div className="empty-state">
          <p>Không tải được tin nhắn.</p>
          <button type="button" className="btn btn-outline" onClick={() => refetch()}>Thử lại</button>
        </div>
      ) : (
        <div className="admin-table-container">
          <table className="admin-table contact-table">
            <thead>
              <tr>
                <th>Người gửi</th>
                <th>Chủ đề</th>
                <th>Thời gian</th>
                <th>Trạng thái</th>
                <th>Hành động</th>
              </tr>
            </thead>
            <tbody>
              {visible.length > 0 ? visible.map(m => (
                <tr key={m.id}>
                  <td>
                    <strong className="contact-table__text">{m.fullName}</strong>
                    <small className="contact-table__text">{m.email}</small>
                  </td>
                  <td><div className="contact-table__text">{m.subject}</div></td>
                  <td>{formatDateTime(m.createdAt)}</td>
                  <td><span className={`status status--${m.status}`}>{STATUS_LABELS[m.status] ?? m.status}</span></td>
                  <td>
                    <button type="button" className="btn-edit" onClick={() => setSelectedId(m.id)}>
                      <FaEye /> Xem
                    </button>
                  </td>
                </tr>
              )) : (
                <tr>
                  <td colSpan={5} style={{ textAlign: 'center' }}>
                    {needle ? 'Không có tin nhắn nào khớp.' : filter === 'NEW' ? 'Không còn tin nhắn nào chưa xử lý.' : 'Chưa có tin nhắn nào.'}
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      )}

      {selected && (
        <div className="modal-overlay" onClick={() => setSelectedId(null)}>
          <div className="modal-content contact-detail" role="dialog" aria-modal="true" aria-labelledby="contact-detail-title" onClick={e => e.stopPropagation()}>
            <h3 id="contact-detail-title">{selected.subject}</h3>
            <dl>
              <dt>Người gửi</dt>
              <dd>{selected.fullName}</dd>
              <dt>Email</dt>
              <dd>{selected.email}</dd>
              <dt>Thời gian</dt>
              <dd>{formatDateTime(selected.createdAt)}</dd>
              <dt>Trạng thái</dt>
              <dd><span className={`status status--${selected.status}`}>{STATUS_LABELS[selected.status] ?? selected.status}</span></dd>
            </dl>
            <p className="contact-detail__message">{selected.message}</p>
            <div className="modal-actions">
              <button type="button" className="btn btn-outline" onClick={() => setSelectedId(null)}>Đóng</button>
              <a className="btn btn-outline" href={replyLink(selected)}><FaReply /> Trả lời qua email</a>
              <button type="button" className="btn btn-primary" disabled={saving} onClick={() => handleToggle(selected)}>
                {selected.status === 'NEW' ? <><FaCheckCircle /> Đánh dấu đã xử lý</> : <><FaUndo /> Mở lại</>}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

export default ContactManagement;
