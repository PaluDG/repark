export type Role = 'ADMIN' | 'RESIDENT';
export interface Profile { id:string; name:string; email:string; role:Role; }
export interface FreeInterval { availabilityId:string; startsAt:string; endsAt:string; }
export interface Spot { id:string; label:string; level:string; ownerName:string; mine:boolean; freeIntervals:FreeInterval[]; }
export interface Availability { id:string; spotId:string; label:string; startsAt:string; endsAt:string; reservations:number; }
export interface Booking { id:string; spotId:string; label:string; level:string; startsAt:string; endsAt:string; status:'ACTIVE'|'CANCELLED'; }
export interface Resident { id:string; name:string; email:string; }
export interface AdminSpot { id:string; label:string; level:string; ownerId:string|null; ownerName:string; active:boolean; }
export interface Overview { spots:number; assigned:number; residents:number; upcomingBookings:number; openWindows:number; }
export interface Invite { code:string; expiresAt:string; }
