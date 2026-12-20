import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  BatchResponse,
  CreateBatchPayload,
  EventFormPayload,
  EventMetricsResponse,
  EventResponse,
  StaffMemberResponse,
} from '../models/api.models';

export interface PublicEventFilter {
  search?: string;
  location?: string;
  from?: string;
  to?: string;
}

@Injectable({ providedIn: 'root' })
export class EventService {
  private readonly http = inject(HttpClient);
  private readonly api = environment.apiUrl;

  listPublicEvents(filter: PublicEventFilter = {}): Observable<EventResponse[]> {
    let params = new HttpParams();
    if (filter.search?.trim()) params = params.set('search', filter.search.trim());
    if (filter.location?.trim()) params = params.set('location', filter.location.trim());
    if (filter.from) params = params.set('from', filter.from);
    if (filter.to) params = params.set('to', filter.to);
    return this.http.get<EventResponse[]>(`${this.api}/events`, { params });
  }

  getEventById(id: string): Observable<EventResponse> {
    return this.http.get<EventResponse>(`${this.api}/events/${id}`);
  }

  listOrganizerEvents(): Observable<EventResponse[]> {
    return this.http.get<EventResponse[]>(`${this.api}/organizer/events`);
  }

  createEvent(payload: EventFormPayload): Observable<EventResponse> {
    return this.http.post<EventResponse>(`${this.api}/events`, payload);
  }

  updateEvent(id: string, payload: EventFormPayload): Observable<EventResponse> {
    return this.http.put<EventResponse>(`${this.api}/events/${id}`, payload);
  }

  deleteEvent(id: string): Observable<void> {
    return this.http.delete<void>(`${this.api}/events/${id}`);
  }

  publishEvent(id: string): Observable<EventResponse> {
    return this.http.post<EventResponse>(`${this.api}/events/${id}/publish`, {});
  }

  createBatch(eventId: string, payload: CreateBatchPayload): Observable<BatchResponse> {
    return this.http.post<BatchResponse>(`${this.api}/events/${eventId}/batches`, payload);
  }

  updateBatch(batchId: string, payload: CreateBatchPayload): Observable<BatchResponse> {
    return this.http.put<BatchResponse>(`${this.api}/batches/${batchId}`, payload);
  }

  getEventMetrics(eventId: string): Observable<EventMetricsResponse> {
    return this.http.get<EventMetricsResponse>(`${this.api}/events/${eventId}/metrics`);
  }

  listStaff(eventId: string): Observable<StaffMemberResponse[]> {
    return this.http.get<StaffMemberResponse[]>(`${this.api}/events/${eventId}/staff`);
  }

  addStaff(eventId: string, email: string): Observable<StaffMemberResponse> {
    return this.http.post<StaffMemberResponse>(`${this.api}/events/${eventId}/staff`, { email });
  }

  removeStaff(eventId: string, userId: string): Observable<void> {
    return this.http.delete<void>(`${this.api}/events/${eventId}/staff/${userId}`);
  }
}