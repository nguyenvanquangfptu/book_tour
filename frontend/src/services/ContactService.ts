import api from '../api/axiosConfig';

export type ContactStatus = 'NEW' | 'RESOLVED';

/** Tin nhắn khách gửi từ trang Liên hệ. */
export interface ContactMessage {
  id: number;
  fullName: string;
  email: string;
  subject: string;
  message: string;
  status: ContactStatus;
  createdAt: string;
}

export const ContactService = {
  getAll: async (): Promise<ContactMessage[]> => {
    const response = await api.get('/contacts');
    return response.data;
  },

  updateStatus: async (id: number, status: ContactStatus) => {
    await api.put(`/contacts/${id}/status?status=${status}`);
  },
};
