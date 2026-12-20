import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { CheckInPayload, CheckInResponse, EventResponse } from '../models/api.models';

@Injectable({ providedIn: 'root' })
export class CheckInService {
  private readonly http = inject(HttpClient);
  private readonly api = environment.apiUrl;

  getAccessibleEvents(): Observable<EventResponse[]> {
    return this.http.get<EventResponse[]>(`${this.api}/check-in/events`);
  }

  performCheckIn(payload: CheckInPayload): Observable<CheckInResponse> {
    return this.http.post<CheckInResponse>(`${this.api}/check-in`, payload);
  }
}