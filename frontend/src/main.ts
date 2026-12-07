import { bootstrapApplication } from '@angular/platform-browser';
import { HttpInterceptorFn, provideHttpClient, withInterceptors, withXsrfConfiguration } from '@angular/common/http';
import { provideRouter, Routes } from '@angular/router';
import { AppComponent } from './app/app.component';
import { ShellComponent } from './app/shell.component';

// Keep browser session cookies on every request to RePark's same-origin API.
// XSRF is handled separately by Angular's built-in cookie-to-header interceptor.
const apiCredentials: HttpInterceptorFn = (request, next) =>
  next(request.url.startsWith('/api/') ? request.clone({ withCredentials: true }) : request);

const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'home' },
  { path: ':page', component: ShellComponent },
  { path: '**', redirectTo: 'home' }
];
bootstrapApplication(AppComponent, {
  providers: [provideRouter(routes),provideHttpClient(withInterceptors([apiCredentials]),withXsrfConfiguration({
    cookieName: 'XSRF-TOKEN',headerName: 'X-XSRF-TOKEN'
  }))]
}).catch(error => console.error(error));
