import { useQueryClient } from '@tanstack/react-query';
import { useLocation, useNavigate } from 'react-router-dom';

/** Đưa khách về đúng trang họ đang xem trước khi bị yêu cầu đăng nhập. */
export const useFinishLogin = () => {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const from = useLocation().state?.from;

  return () => {
    // Bỏ dữ liệu đã nạp cho tài khoản trước: đơn hàng, hồ sơ được giữ 5 phút
    // trong bộ nhớ, người đăng nhập sau trên cùng tab sẽ nhìn thấy.
    queryClient.clear();

    if (typeof from === 'string') {
      navigate(from, { replace: true });
    } else if (from?.pathname) {
      navigate(from.pathname + (from.search ?? ''), { replace: true, state: from.state });
    } else {
      navigate('/', { replace: true });
    }
  };
};
