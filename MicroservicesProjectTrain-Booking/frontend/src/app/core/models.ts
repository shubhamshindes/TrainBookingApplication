export interface Train {
  id: number;
  name: string;
  source: string;
  destination: string;
  availableSeats: number;
  farePerSeat: number | null;
}

export interface User {
  id: number;
  userName: string;
  email: string;
  phoneNumber?: string | null;
  phoneVerified?: boolean;
  roles: string[];
}

export interface Booking {
  bookingId: number;
  trainId: number;
  trainName: string;
  username: string;
  seatsBooked: number;
  farePerSeat?: number | null;
  totalFare?: number | null;
}

export interface Transaction {
  id: number;
  transactionId: string;
  bookingId: number;
  amount: number;
  status: 'SUCCESS' | 'REFUNDED' | string;
  createdAt: string;
}

export interface TrainListResponse {
  data?: Train[];
}

export interface BookingListResponse {
  bookings: Booking[];
}
