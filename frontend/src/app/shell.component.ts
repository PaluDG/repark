import { CommonModule } from '@angular/common';
import { Component, HostListener, OnDestroy, OnInit, NgZone, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { Subscription, forkJoin } from 'rxjs';
import { ApiService } from './api.service';
import { Profile, Spot, FreeInterval, Booking, Availability, AdminSpot, Resident, Overview, Invite } from './models';

type Page = 'home'|'parking'|'share'|'bookings'|'admin';
interface Selection { spot:Spot; interval:FreeInterval; }
type Confirmation =
  | { kind:'archive'; spot:AdminSpot }
  | { kind:'cancel-booking'; booking:Booking }
  | { kind:'remove-availability'; window:Availability };


@Component({
  selector:'app-shell',standalone:true,imports:[CommonModule,FormsModule],
  templateUrl:'./shell.component.html'
})
export class ShellComponent implements OnInit, OnDestroy {
  private readonly api=inject(ApiService);
  private readonly router=inject(Router);
  private readonly route=inject(ActivatedRoute);
  private readonly zone=inject(NgZone);

  readonly validPages:Page[]=['home','parking','share','bookings','admin'];
  readonly page=signal<Page>('home');
  readonly user=signal<Profile|null>(null);
  readonly initialLoading=signal(true);
  readonly liveConnected=signal(false);
  readonly busy=signal(false);
  readonly error=signal('');
  readonly notice=signal('');
  readonly mode=signal<'login'|'register'>('login');
  readonly spots=signal<Spot[]>([]);
  readonly myAvailability=signal<Availability[]>([]);
  readonly bookings=signal<Booking[]>([]);
  readonly adminSpots=signal<AdminSpot[]>([]);
  readonly residents=signal<Resident[]>([]);
  readonly overview=signal<Overview|null>(null);
  readonly invite=signal<Invite|null>(null);
  readonly selection=signal<Selection|null>(null);
  readonly confirmation=signal<Confirmation|null>(null);
  readonly dialogError=signal('');
  readonly search=signal('');
  readonly freeOnly=signal(false);
  readonly filtered= computed(() => this.spots().filter(s =>
    (!this.freeOnly() || s.freeIntervals.length>0) &&
    `${s.label} ${s.level} ${s.ownerName}`.toLowerCase().includes(this.search().toLowerCase())));
  readonly mySpots=computed(() => this.spots().filter(s => s.mine));
  readonly freeSpots=computed(() => this.spots().filter(s => s.freeIntervals.length>0));
  readonly upcoming=computed(() => this.bookings().filter(b => b.status==='ACTIVE'));

  loginEmail=''; loginPassword=''; registerName=''; inviteCode='';
  shareSpotId=''; shareStart=''; shareEnd='';
  bookingStart=''; bookingEnd='';
  editId:string|null=null; spotLabel=''; spotLevel='Ground level'; spotOwnerId='';
  copyStatus='';
  private returnFocus:HTMLElement|null=null;
  readonly today=new Date();
  // One SSE stream per logged-in tab. It sends no parking or account data;
  // the notification just triggers our existing authenticated GET requests.
  private liveEvents: EventSource|null=null;
  private livePoll: ReturnType<typeof setInterval>|null=null;
  private liveRefreshTimer: ReturnType<typeof setTimeout>|null=null;
  private lastLiveSync=0;
  private spotsLoad: Subscription|null=null;
  private refreshPending=false;
  private adminLoad: Subscription|null=null;
  private routeSubscription: Subscription|null=null;


  ngOnInit():void {
    this.routeSubscription=this.route.paramMap.subscribe(params => {
      const name=params.get('page') || 'home';
      if(!this.validPages.includes(name as Page)) { void this.router.navigateByUrl('/home'); return; }
      this.page.set(name as Page);
      if(name==='admin' && this.user()?.role !== 'ADMIN' && this.user()) void this.router.navigateByUrl('/home');
    });
    const start=new Date(); start.setMinutes(Math.ceil((start.getMinutes()+15)/15)*15,0,0);
    this.shareStart=this.local(start); this.shareEnd=this.local(new Date(start.getTime()+2*3600_000));
    this.api.csrf().subscribe({
      next:()=>this.api.me().subscribe({
        next:profile=>{this.user.set(profile); this.initialLoading.set(false); this.refresh(); this.startLiveUpdates();},
        // A 401/403 here means there is no usable saved login, not that the
        // resident was banned. Show the login form rather than stale UI state.
        error:e=>{this.initialLoading.set(false);if((e as HttpErrorResponse).status>=500) this.error.set(this.message(e));}
      }),
      error:()=>{this.initialLoading.set(false);this.error.set('Unable to reach the server. Please check the connection.');}
    });
  }
  nav(page:Page):void { this.dismiss();void this.router.navigateByUrl('/'+page); }
  dismiss():void { this.error.set('');this.notice.set(''); }
  message(e:unknown):string {
    const response=e as HttpErrorResponse;
    if(response.status===0) return 'Cannot connect to the server. Check that it is running.';
    if(response.status===401) return 'Your sign-in session ended. Please sign in again.';
    if(response.status===403) return typeof response.error?.message==='string'
      ? response.error.message
      : 'This request was denied. Refresh the page and try again; if it persists, contact your building administrator.';
    return typeof response.error?.message==='string' ? response.error.message : 'Something went wrong. Please try again.';
  }
  private onLoadFailure(e:unknown):void {
    // Expired cookie/session: stop displaying an apparently signed-in account.
    if((e as HttpErrorResponse).status===401) {
      this.stopLiveUpdates(); this.user.set(null);
      this.spots.set([]);this.bookings.set([]);this.myAvailability.set([]);
      this.adminSpots.set([]);this.residents.set([]);this.overview.set(null);
    }
    this.error.set(this.message(e));
  }
  signIn():void {
    this.dismiss(); this.busy.set(true);
    this.api.login(this.loginEmail,this.loginPassword).subscribe({
      next:profile=>{
        this.user.set(profile);this.loginPassword='';
        // Complete post-login CSRF initialization before enabling any actions.
        this.api.csrf().subscribe({
          next:()=>{this.busy.set(false);this.nav('home');this.refresh();this.startLiveUpdates();},
          error:e=>{this.busy.set(false);this.error.set('Signed in, but the security check could not finish. '+this.message(e));}
        });
      },
      error:e=>{this.busy.set(false); this.error.set(this.message(e));}
    });
  }
  signUp():void {
    this.dismiss(); this.busy.set(true);
    this.api.register(this.registerName,this.loginEmail,this.loginPassword,this.inviteCode).subscribe({
      next:()=>{this.busy.set(false);this.signIn();},
      error:e=>{this.busy.set(false);this.error.set(this.message(e));}
    });
  }
  signOut():void {
    this.dismiss();this.api.logout().subscribe({
      next:()=>{this.stopLiveUpdates();this.user.set(null);this.spots.set([]);this.bookings.set([]);
        this.myAvailability.set([]);this.invite.set(null);this.api.csrf().subscribe();},
      error:e=>this.error.set(this.message(e))
    });
  }
  /** Normal loads are user-visible; background refreshes fail quietly unless the session ends. */
  refresh(silent=false):void {
    if(!this.user()) return;
    // Serialize data loads. A change during a slow request queues a new read,
    // instead of cancelling requests forever on slower mobile connections.
    if(this.spotsLoad && !this.spotsLoad.closed) {
      this.refreshPending=true;
      return;
    }
    this.spotsLoad=forkJoin({spots:this.api.spots(),mine:this.api.mine(),bookings:this.api.bookings()}).subscribe({
      next:result=>{
        this.spots.set(result.spots);this.myAvailability.set(result.mine);this.bookings.set(result.bookings);
        this.lastLiveSync=Date.now();
        if(!this.mySpots().some(spot=>spot.id===this.shareSpotId))
          this.shareSpotId=this.mySpots()[0]?.id || '';
      },
      error:e=>{ if(!silent || (e as HttpErrorResponse).status===401) this.onLoadFailure(e); this.finishRefresh(); },
      complete:()=>this.finishRefresh()
    });
    if(this.user()?.role==='ADMIN') this.refreshAdmin(silent);
  }
  private finishRefresh():void {
    if(!this.refreshPending || !this.user()) return;
    this.refreshPending=false;
    setTimeout(()=>{ if(this.user()) this.refresh(true); },0);
  }
  refreshAdmin(silent=false):void {
    if(this.user()?.role!=='ADMIN') return;
    this.adminLoad?.unsubscribe();
    this.adminLoad=forkJoin({overview:this.api.overview(),spots:this.api.adminSpots(),residents:this.api.residents()}).subscribe({
      next:result=>{this.overview.set(result.overview);this.adminSpots.set(result.spots);this.residents.set(result.residents);},
      error:e=>{ if(!silent || (e as HttpErrorResponse).status===401) this.onLoadFailure(e); }
    });
  }

  private scheduleLiveRefresh():void {
    if(!this.user() || document.hidden || this.liveRefreshTimer) return;
    // A burst of commits (or reconnects) becomes a single data reload.
    this.liveRefreshTimer=setTimeout(()=>{
      this.liveRefreshTimer=null;
      if(this.user() && !document.hidden) this.refresh(true);
    },250);
  }

  private startLiveUpdates():void {
    if(this.liveEvents || !this.user()) return;
    if(typeof EventSource!=='undefined') {
      const source=new EventSource('/api/events',{withCredentials:true});
      this.liveEvents=source;
      source.addEventListener('parking-changed',()=>this.zone.run(()=>this.scheduleLiveRefresh()));
      source.onopen=()=>this.zone.run(()=>{
        this.liveConnected.set(true);
        // Catch up with events missed while a device was asleep or disconnected.
        this.scheduleLiveRefresh();
      });
      source.onerror=()=>this.zone.run(()=>this.liveConnected.set(false));
      // EventSource automatically reconnects. Do not recreate it on each error.
    }
    // Backup for lost connections and time-based expiry, without a page reload.
    this.livePoll=setInterval(()=>{
      if(!this.user() || document.hidden) return;
      if(!this.liveConnected() || Date.now()-this.lastLiveSync>60_000)
        this.scheduleLiveRefresh();
    },5_000);
  }

  private stopLiveUpdates():void {
    this.refreshPending=false;
    this.liveEvents?.close();this.liveEvents=null;this.liveConnected.set(false);
    if(this.livePoll!==null) {clearInterval(this.livePoll);this.livePoll=null;}
    if(this.liveRefreshTimer!==null) {clearTimeout(this.liveRefreshTimer);this.liveRefreshTimer=null;}
    this.spotsLoad?.unsubscribe();this.adminLoad?.unsubscribe();
  }
  @HostListener('document:visibilitychange') onPageVisibility():void {
    if(!document.hidden) this.scheduleLiveRefresh();
  }
  ngOnDestroy():void {
    this.stopLiveUpdates();
    this.routeSubscription?.unsubscribe();
  }

  local(d:Date):string {
    const p=(n:number)=>String(n).padStart(2,'0');
    return `${d.getFullYear()}-${p(d.getMonth()+1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}`;
  }
  inRange(date:string,min:string,max:string):boolean {
    return Number.isFinite(new Date(date).getTime()) && new Date(date).getTime()>=new Date(min).getTime() && new Date(date).getTime()<=new Date(max).getTime();
  }
  setShareDuration(hours:number):void {
    const start=new Date(this.shareStart);
    if(Number.isFinite(start.getTime())) this.shareEnd=this.local(new Date(start.getTime()+hours*3600_000));
  }
  publish():void {
    this.dismiss();
    if(!this.shareSpotId || !this.validDates(this.shareStart,this.shareEnd)) {
      this.error.set('Choose your parking spot and a valid start and end time.');return;
    }
    this.busy.set(true);
    this.api.publish(this.shareSpotId,new Date(this.shareStart).toISOString(),new Date(this.shareEnd).toISOString()).subscribe({
      next:()=>{this.busy.set(false);this.notice.set('Your parking spot is now shared. Thank you!');this.refresh();},
      error:e=>{this.busy.set(false);this.error.set(this.message(e));}
    });
  }
  unpublish(window:Availability):void {
    if(window.reservations>0) return;
    this.openConfirmation({kind:'remove-availability',window});
  }
  choose(spot:Spot,interval:FreeInterval):void {
    this.dismiss();this.returnFocus=document.activeElement instanceof HTMLElement ? document.activeElement : null;
    this.selection.set({spot,interval});
    setTimeout(()=>document.getElementById('bookingStart')?.focus(),0);
    const start=new Date(interval.startsAt);
    this.bookingStart=this.local(start);
    const end=Math.min(new Date(interval.endsAt).getTime(),start.getTime()+3600_000);
    this.bookingEnd=this.local(new Date(end));
  }
  @HostListener('document:keydown', ['$event']) onDialogKey(event:KeyboardEvent):void {
    if(!this.selection() && !this.confirmation()) return;
    if(event.key==='Escape') {
      if(this.busy()) return; // Do not interrupt an in-flight destructive action.
      event.preventDefault();this.closeDialog();return;
    }
    if(event.key==='Tab') {
      const dialog=document.querySelector<HTMLElement>('.dialog-backdrop [role="dialog"]');
      const controls=Array.from(dialog?.querySelectorAll<HTMLElement>(
        'button:not([disabled]),input:not([disabled]),select:not([disabled]),textarea:not([disabled]),[tabindex]:not([tabindex="-1"])')??[])
        .filter(control=>control.getClientRects().length>0);
      if(!controls.length) {event.preventDefault();dialog?.focus();return;}
      const first=controls[0],last=controls[controls.length-1];
      if(event.shiftKey && (document.activeElement===first || document.activeElement===dialog)) {event.preventDefault();last.focus();}
      else if(!event.shiftKey && (document.activeElement===last || document.activeElement===dialog)) {event.preventDefault();first.focus();}
    }
  }
  closeDialog():void {
    if(this.confirmation() && this.busy()) return;
    this.selection.set(null);this.confirmation.set(null);this.dialogError.set('');
    const previous=this.returnFocus;this.returnFocus=null;
    setTimeout(()=>{if(previous?.isConnected) previous.focus();},0);
  }
  openConfirmation(action:Confirmation):void {
    if(this.busy()) return;
    this.returnFocus=document.activeElement instanceof HTMLElement ? document.activeElement : null;
    this.dialogError.set('');
    this.confirmation.set(action);
    // The safe choice is focused first, and Escape restores the triggering button.
    setTimeout(()=>document.getElementById('confirmationCancel')?.focus(),0);
  }
  confirmAction():void {
    const action=this.confirmation();
    if(!action || this.busy()) return;
    this.dialogError.set('');this.dismiss();this.busy.set(true);
    const request=action.kind==='archive' ? this.api.removeSpot(action.spot.id) :
      action.kind==='cancel-booking' ? this.api.cancel(action.booking.id) :
        this.api.unpublish(action.window.id);
    const success=action.kind==='archive' ? 'Parking space archived.' :
      action.kind==='cancel-booking' ? 'Booking cancelled.' : 'Availability removed.';
    request.subscribe({
      next:()=>{this.busy.set(false);this.closeDialog();this.notice.set(success);this.refresh();},
      error:e=>{this.busy.set(false);this.dialogError.set(this.message(e));}
    });
  }
  setBookingDuration(minutes:number):void {
    const selected=this.selection(); if(!selected) return;
    const start=new Date(this.bookingStart);
    const end=Math.min(new Date(selected.interval.endsAt).getTime(),start.getTime()+minutes*60000);
    if(Number.isFinite(end)) this.bookingEnd=this.local(new Date(end));
  }
  validDates(start:string,end:string):boolean {
    return !!start && !!end && Number.isFinite(new Date(start).getTime()) &&
      Number.isFinite(new Date(end).getTime()) && new Date(end)>new Date(start);
  }
  reserve():void {
    const selected=this.selection(); if(!selected) return;
    this.dismiss();
    if(!this.validDates(this.bookingStart,this.bookingEnd) ||
       new Date(this.bookingStart)<new Date(selected.interval.startsAt) ||
       new Date(this.bookingEnd)>new Date(selected.interval.endsAt)) {
      this.error.set('Choose a start and end time inside the available period.');return;
    }
    this.busy.set(true);
    this.api.reserve(selected.interval.availabilityId,new Date(this.bookingStart).toISOString(),new Date(this.bookingEnd).toISOString()).subscribe({
      next:()=>{this.busy.set(false);this.closeDialog();this.notice.set('Parking reserved! Your visit is all set.');this.refresh();this.nav('bookings');this.notice.set('Parking reserved! Your visit is all set.');},
      error:e=>{this.busy.set(false);this.error.set(this.message(e));}
    });
  }
  cancel(booking:Booking):void {
    this.openConfirmation({kind:'cancel-booking',booking});
  }
  editSpot(s:AdminSpot):void {this.editId=s.id;this.spotLabel=s.label;this.spotLevel=s.level;this.spotOwnerId=s.ownerId||'';this.dismiss();}
  clearEditor():void {this.editId=null;this.spotLabel='';this.spotLevel='Ground level';this.spotOwnerId='';}
  saveSpot():void {
    this.dismiss(); if(!this.spotLabel.trim() || !this.spotLevel.trim()) {this.error.set('Enter a space name and location.');return;}
    this.busy.set(true);
    const owner=this.spotOwnerId||null;
    const request=this.editId ? this.api.updateSpot(this.editId,this.spotLabel,this.spotLevel,owner) :
      this.api.createSpot(this.spotLabel,this.spotLevel,owner);
    request.subscribe({
      next:()=>{this.busy.set(false);this.clearEditor();this.notice.set('Parking space saved.');this.refresh();},
      error:e=>{this.busy.set(false);this.error.set(this.message(e));}
    });
  }
  removeSpot(s:AdminSpot):void {
    this.openConfirmation({kind:'archive',spot:s});
  }
  createInvitation():void {
    this.dismiss();this.api.invite().subscribe({next:invite=>{this.invite.set(invite);this.copyStatus='';},error:e=>this.error.set(this.message(e))});
  }
  async copyCode():Promise<void> {
    const code=this.invite()?.code; if(!code) return;
    try {await navigator.clipboard.writeText(code);this.copyStatus='Copied';}
    catch {this.copyStatus='Select the code above to copy it.';}
  }
  initials():string {return (this.user()?.name||'?').trim().split(/\s+/).slice(0,2).map(s=>s[0].toUpperCase()).join('');}
}
