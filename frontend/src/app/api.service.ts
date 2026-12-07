import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, switchMap } from 'rxjs';
import { Profile, Spot, Availability, Booking, Resident, AdminSpot, Overview, Invite } from './models';

@Injectable({providedIn:'root'})
export class ApiService {
  private http=inject(HttpClient);
  /**
   * Refresh the cookie-backed CSRF token directly before every state-changing call.
   * Spring Security may rotate the token after authentication/logout; fetching it
   * here avoids races and makes an ordinary browser reload safe. CSRF stays ON.
   */
  csrf():Observable<{token:string}> { return this.http.get<{token:string}>('/api/auth/csrf'); }
  private mutation<T>(send:()=>Observable<T>):Observable<T> {
    return this.csrf().pipe(switchMap(() => send()));
  }
  me():Observable<Profile> { return this.http.get<Profile>('/api/auth/me'); }
  login(email:string,password:string):Observable<Profile> { return this.mutation(() => this.http.post<Profile>('/api/auth/login',{email,password})); }
  register(name:string,email:string,password:string,inviteCode:string):Observable<Profile> {
    return this.mutation(() => this.http.post<Profile>('/api/auth/register',{name,email,password,inviteCode}));
  }
  logout():Observable<void> { return this.mutation(() => this.http.post<void>('/api/auth/logout',{})); }
  spots():Observable<Spot[]> { return this.http.get<Spot[]>('/api/spots'); }
  mine():Observable<Availability[]> { return this.http.get<Availability[]>('/api/availability/mine'); }
  publish(spotId:string,startsAt:string,endsAt:string):Observable<Availability> {
    return this.mutation(() => this.http.post<Availability>('/api/availability',{spotId,startsAt,endsAt}));
  }
  unpublish(id:string):Observable<void> { return this.mutation(() => this.http.delete<void>(`/api/availability/${id}`)); }
  bookings():Observable<Booking[]> { return this.http.get<Booking[]>('/api/reservations/mine'); }
  reserve(availabilityId:string,startsAt:string,endsAt:string):Observable<Booking> {
    return this.mutation(() => this.http.post<Booking>('/api/reservations',{availabilityId,startsAt,endsAt}));
  }
  cancel(id:string):Observable<void> { return this.mutation(() => this.http.delete<void>(`/api/reservations/${id}`)); }
  overview():Observable<Overview> { return this.http.get<Overview>('/api/admin/overview'); }
  residents():Observable<Resident[]> { return this.http.get<Resident[]>('/api/admin/residents'); }
  adminSpots():Observable<AdminSpot[]> { return this.http.get<AdminSpot[]>('/api/admin/spots'); }
  createSpot(label:string,level:string,ownerId:string|null):Observable<AdminSpot> {
    return this.mutation(() => this.http.post<AdminSpot>('/api/admin/spots',{label,level,ownerId}));
  }
  updateSpot(id:string,label:string,level:string,ownerId:string|null):Observable<AdminSpot> {
    return this.mutation(() => this.http.put<AdminSpot>(`/api/admin/spots/${id}`,{label,level,ownerId}));
  }
  removeSpot(id:string):Observable<void> { return this.mutation(() => this.http.delete<void>(`/api/admin/spots/${id}`)); }
  invite():Observable<Invite> { return this.mutation(() => this.http.post<Invite>('/api/admin/invitations',{})); }
}
