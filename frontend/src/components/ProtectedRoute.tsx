import React, { useState } from 'react';
import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { useAuthStore } from '../store/useAuthStore';

interface ProtectedRouteProps {
  requiredRole?: string;
}

const ProtectedRoute: React.FC<ProtectedRouteProps> = ({ requiredRole }) => {
  const isAuthenticated = useAuthStore(state => state.isAuthenticated);
  const user = useAuthStore(state => state.user);
  const location = useLocation();
  // Đang đăng nhập rồi mới thành chưa đăng nhập nghĩa là khách vừa bấm đăng xuất:
  // người đăng nhập kế tiếp không nên bị đưa về trang của người trước.
  const [arrivedSignedIn] = useState(isAuthenticated);

  if (!isAuthenticated) {
    // Kèm cả location.state: trang thanh toán nhận tour, ngày đi, số khách qua đó.
    return <Navigate to="/login" replace state={arrivedSignedIn ? undefined : { from: location }} />;
  }

  if (requiredRole && user?.role !== requiredRole) {
    return <Navigate to="/" replace />;
  }

  return <Outlet />;
};

export default ProtectedRoute;
