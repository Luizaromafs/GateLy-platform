import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { RegistrationResponse } from '../models/api.models';

@Injectable({ providedIn: 'root' })
export class RegistrationService {
  private readonly http = inject(HttpClient);
  private readonly api = environment.apiUrl;

  registerInBatch(batchId: string): Observable<RegistrationResponse> {
    return this.http.post<RegistrationResponse>(`${this.api}/batches/${batchId}/register`, {});
  }

  getMyRegistrations(): Observable<RegistrationResponse[]> {
    return this.http.get<RegistrationResponse[]>(`${this.api}/me/registrations`);
  }

  getQrCodeBlob(registrationId: string): Observable<Blob> {
    return this.http.get(`${this.api}/registrations/${registrationId}/qrcode`, {
      responseType: 'blob',
    });
  }

  getCertificateBlob(registrationId: string): Observable<Blob> {
    return this.http.get(`${this.api}/registrations/${registrationId}/certificate`, {
      responseType: 'blob',
    });
  }
}