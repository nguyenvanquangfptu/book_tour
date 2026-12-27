import { useQuery } from '@tanstack/react-query';
import { ContactService } from '../services/ContactService';

export const CONTACT_MESSAGES_KEY = ['contact-messages'];

/**
 * Menu quản trị (số tin chưa xử lý) và trang tin nhắn dùng chung một lần tải,
 * nên đánh dấu xong ở trang thì con số ở menu đổi theo.
 */
export const useContactMessages = () =>
  useQuery({
    queryKey: CONTACT_MESSAGES_KEY,
    queryFn: ContactService.getAll,
    staleTime: 0,
    refetchInterval: 60 * 1000,
  });
