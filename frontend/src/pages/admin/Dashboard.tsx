import React, { useState, useEffect } from 'react';
import { 
  BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer
} from 'recharts';
import { FaMoneyBillWave, FaMapMarkedAlt, FaUsers, FaShoppingCart, FaTrophy } from 'react-icons/fa';
import api from '../../api/axiosConfig';
import { formatPrice } from '../../utils/formatPrice';

interface DashboardStats {
  totalRevenue: number;
  totalBookings: number;
  totalTours: number;
  totalUsers: number;
  revenueByMonth: { month: string; revenue: number }[];
  topTours: { tourId: number; tourTitle: string; totalBookings: number; revenue: number }[];
}

const Dashboard: React.FC = () => {
  const [stats, setStats] = useState<DashboardStats | null>(null);
  const [loading, setLoading] = useState(true);
  const [chartView, setChartView] = useState<'MONTH' | 'YEAR'>('MONTH');

  const yearlyData = React.useMemo(() => {
    if (!stats) return [];
    const yearMap: Record<string, number> = {};
    stats.revenueByMonth.forEach(item => {
      const year = item.month.split('-')[0];
      yearMap[year] = (yearMap[year] || 0) + item.revenue;
    });
    return Object.keys(yearMap).map(year => ({ month: year, revenue: yearMap[year] })).sort((a, b) => a.month.localeCompare(b.month));
  }, [stats]);

  const chartData = chartView === 'MONTH' ? (stats ? stats.revenueByMonth : []) : yearlyData;

  useEffect(() => {
    const fetchStats = async () => {
      try {
        const response: any = await api.get('/admin/dashboard/stats');
        setStats(response.data || response);
      } catch (error) {
        console.error("Failed to fetch dashboard stats", error);
      } finally {
        setLoading(false);
      }
    };
    fetchStats();
  }, []);

  if (loading) return <div className="admin-loading">Đang tải thống kê...</div>;
  if (!stats) return <div className="admin-loading">Lỗi tải dữ liệu</div>;

  const cards = [
    { label: 'Tổng Doanh Thu', value: formatPrice(stats.totalRevenue), icon: <FaMoneyBillWave aria-hidden="true" /> },
    { label: 'Đơn Đặt Tour', value: stats.totalBookings, icon: <FaShoppingCart aria-hidden="true" /> },
    { label: 'Số Lượng Tour', value: stats.totalTours, icon: <FaMapMarkedAlt aria-hidden="true" /> },
    { label: 'Số Khách Hàng', value: stats.totalUsers, icon: <FaUsers aria-hidden="true" /> },
  ];

  return (
    <div>
      <div className="admin-header">
        <div>
          <h2>Tổng Quan Bảng Điều Khiển</h2>
          <p>Xin chào Admin, dưới đây là tình hình kinh doanh hiện tại.</p>
        </div>
      </div>

      {/* 4 Cards Thống Kê */}
      <div className="stat-grid">
        {cards.map(card => (
          <div key={card.label} className="panel stat-card">
            {card.icon}
            <div>
              <p>{card.label}</p>
              <strong>{card.value}</strong>
            </div>
          </div>
        ))}
      </div>

      <div className="dashboard-grid">
        {/* Biểu đồ */}
        <div className="panel">
          <div className="dashboard-head">
            <h3>Biểu đồ Doanh Thu</h3>
            <select className="modern-input" value={chartView} onChange={(e) => setChartView(e.target.value as 'MONTH' | 'YEAR')}>
              <option value="MONTH">Theo Tháng</option>
              <option value="YEAR">Theo Năm</option>
            </select>
          </div>
          <div style={{ width: '100%', height: 360 }}>
            <ResponsiveContainer>
              <BarChart data={chartData} margin={{ top: 10, right: 10, left: 0, bottom: 0 }}>
                <CartesianGrid vertical={false} stroke="#e2e7e4" />
                <XAxis dataKey="month" axisLine={false} tickLine={false} tick={{ fill: '#66726c', fontSize: 13 }} dy={10} />
                <YAxis
                  axisLine={false}
                  tickLine={false}
                  tick={{ fill: '#66726c', fontSize: 13 }}
                  width={80}
                  tickFormatter={(value: number) => value.toLocaleString('vi-VN')}
                  dx={-10}
                />
                <Tooltip
                  formatter={(value: any) => [formatPrice(value), 'Doanh thu']}
                  contentStyle={{ borderRadius: '8px', border: '1px solid #e2e7e4' }}
                  cursor={{ fill: 'rgba(20, 108, 67, 0.06)' }}
                />
                <Bar dataKey="revenue" name="Doanh Thu" fill="#146c43" radius={[4, 4, 0, 0]} maxBarSize={24} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>

        {/* Top Tours Table */}
        <div className="panel">
          <div className="dashboard-head">
            <h3><FaTrophy aria-hidden="true" /> Top 5 Tour Bán Chạy Nhất</h3>
          </div>
          <table className="admin-table">
            <thead>
              <tr>
                <th>Tên Tour</th>
                <th>Lượt Đặt</th>
                <th>Doanh Thu</th>
              </tr>
            </thead>
            <tbody>
              {stats.topTours && stats.topTours.length > 0 ? (
                stats.topTours.map((tour, index) => (
                  <tr key={tour.tourId}>
                    <td title={tour.tourTitle}>
                      <span className={`rank ${index < 3 ? 'is-top' : ''}`}>{index + 1}</span>
                      {tour.tourTitle}
                    </td>
                    <td>{tour.totalBookings}</td>
                    <td style={{ whiteSpace: 'nowrap' }}><strong>{formatPrice(tour.revenue)}</strong></td>
                  </tr>
                ))
              ) : (
                <tr>
                  <td colSpan={3}>Chưa có dữ liệu Tour bán chạy</td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};

export default Dashboard;
