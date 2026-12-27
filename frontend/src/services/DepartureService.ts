import api from '../api/axiosConfig';

/** Một đoàn khởi hành. Mỗi ngày của một tour có tối đa một đoàn, sức chứa riêng. */
export interface Departure {
  id: number;
  departureDate: string;
  returnDate: string;
  capacity: number;
  availableSlots: number;
  status: 'OPEN' | 'CLOSED';
  /** Đoàn còn mở, còn chỗ và chưa quá hạn đặt. */
  bookable: boolean;
}

export interface OpenDeparturesRequest {
  from: string;
  to: string;
  weekdays: string[];
  capacity: number;
}

export const DepartureService = {
  /** Các đoàn khách chọn được, gồm cả đoàn vừa hết chỗ. */
  getOpenDepartures: async (tourId: number): Promise<Departure[]> => {
    const response = await api.get(`/tours/${tourId}/departures`);
    return response.data;
  },

  getAllDepartures: async (tourId: number): Promise<Departure[]> => {
    const response = await api.get(`/admin/tours/${tourId}/departures`);
    return response.data;
  },

  /** Trả về câu tóm tắt của máy chủ: mở được bao nhiêu đoàn, bỏ qua bao nhiêu ngày. */
  openDepartures: async (tourId: number, request: OpenDeparturesRequest): Promise<string> => {
    const response = await api.post<unknown, { message: string }>(`/admin/tours/${tourId}/departures`, request);
    return response.message;
  },

  updateDeparture: async (tourId: number, departureId: number, request: Pick<Departure, 'capacity' | 'status'>) => {
    await api.put(`/admin/tours/${tourId}/departures/${departureId}`, request);
  },

  deleteDeparture: async (tourId: number, departureId: number) => {
    await api.delete(`/admin/tours/${tourId}/departures/${departureId}`);
  },
};
