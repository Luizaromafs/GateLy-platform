export type Role = 'PARTICIPANT' | 'ORGANIZER' | 'STAFF';
export type EventStatus = 'DRAFT' | 'PUBLISHED' | 'CANCELLED';
export type RegistrationStatus = 'CONFIRMED' | 'CANCELLED';

export interface UserSummary {
  id: string;
  name: string;
  email: string;
  role: Role;
  createdAt: string;
}

export interface AuthResponse {
  token: string;
  user: UserSummary;
}

export interface RegisterPayload {
  name: string;
  email: string;
  password: string;
  role: Role;
}

export interface LoginPayload {
  email: string;
  password: string;
}

export interface BatchResponse {
  id: string;
  eventId: string;
  name: string;
  capacity: number;
  priceCents: number;
  soldCount: number;
  remainingSlots: number;
  soldOut: boolean;
  startsAt: string;
  endsAt: string;
  createdAt: string;
}

export interface CreateBatchPayload {
  name: string;
  capacity: number;
  priceCents: number;
  startsAt: string;
  endsAt: string;
}

export interface EventResponse {
  id: string;
  organizerId: string;
  organizerName: string;
  title: string;
  description: string | null;
  location: string;
  startsAt: string;
  endsAt: string;
  bannerUrl: string | null;
  status: EventStatus;
  createdAt: string;
  batches: BatchResponse[];
}

export interface EventFormPayload {
  title: string;
  description: string | null;
  location: string;
  startsAt: string;
  endsAt: string;
  bannerUrl: string | null;
}

export interface RegistrationResponse {
  id: string;
  eventId: string;
  eventTitle: string;
  eventLocation: string;
  eventStartsAt: string;
  eventEndsAt: string;
  eventBannerUrl: string | null;
  batchId: string;
  batchName: string;
  priceCents: number;
  status: RegistrationStatus;
  qrToken: string;
  checkedIn: boolean;
  checkedInAt: string | null;
  createdAt: string;
}

export interface CheckInPayload {
  qrToken: string;
  eventId: string;
}

export interface CheckInResponse {
  checkInId: string;
  registrationId: string;
  eventId: string;
  eventTitle: string;
  batchName: string;
  participantName: string;
  participantEmail: string;
  checkedInAt: string;
  message: string;
}

export interface BatchSalesMetric {
  batchId: string;
  batchName: string;
  capacity: number;
  soldCount: number;
  remainingSlots: number;
  priceCents: number;
  revenueCents: number;
  soldOut: boolean;
}

export interface EventMetricsResponse {
  eventId: string;
  eventTitle: string;
  totalRegistrations: number;
  totalCheckedIn: number;
  soldOutBatches: number;
  attendanceRate: number;
  salesByBatch: BatchSalesMetric[];
}

export interface StaffMemberResponse {
  userId: string;
  name: string;
  email: string;
  role: Role;
}

export interface ApiErrorResponse {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
  details: string[];
}