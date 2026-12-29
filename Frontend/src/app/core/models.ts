export const CATEGORIES = ['Musique', 'Théâtre', 'Cinéma', 'Sport', 'Atelier', 'Festival'] as const;

export interface EventItem {
  id: number;
  organizerId: number;
  organizerName?: string;
  title: string;
  description: string | null;
  category: string | null;
  location: string;
  dateTime: string;
  price: number;
  capacity: number;
  seatsLeft: number;
  status: 'DRAFT' | 'PUBLISHED' | 'CANCELLED' | 'SOLD_OUT';
}

export interface Reservation {
  id: string;
  eventId: number;
  eventTitle: string;
  eventDate: string;
  location: string;
  quantity: number;
  amount: number;
  status: 'PENDING' | 'CONFIRMED' | 'CANCELLED';
  paymentId: string | null;
}

export interface Payment {
  id: string;
  amount: number;
  status: 'INITIATED' | 'SUCCESS' | 'FAILED' | 'EXPIRED';
  expiresAt: string;
}

export interface Ticket {
  id: string;
  qrCode: string;
  seats: number;
}

export interface Customer {
  id: string;
  name: string;
  email: string;
  phone: string | null;
  preferences: { city: string | null; categories: string[] } | null;
  status: 'ACTIVE' | 'BLOCKED';
}

export interface Organizer {
  id: number;
  displayName: string;
  description: string | null;
  email: string;
  status: 'PENDING' | 'APPROVED' | 'SUSPENDED';
}

export interface EventSales {
  eventId: number;
  seatsSold: number;
  revenue: number;
}

export interface NotificationItem {
  id: string;
  type: string;
  email: string;
  subject: string;
  status: 'PENDING' | 'SENDING' | 'SENT' | 'FAILED';
  attempts: number;
  lastError: string | null;
  createdAt: string;
}
