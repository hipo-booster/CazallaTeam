import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { map } from 'rxjs';
import { Shop } from './shop';

@Component({
  selector: 'app-root',
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  template: `
    <header class="site-header">
      <div class="site-header-inner">
        <a routerLink="/" class="wordmark">amaz<span>off</span></a>
        <form class="site-search" role="search" (submit)="$event.preventDefault(); search(searchInput.value)">
          <input #searchInput type="search" aria-label="Buscar en amazoff" placeholder="Buscar en amazoff"
                 [value]="searchQuery()" />
          <button type="submit" aria-label="Buscar">
            <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
              <circle cx="10.5" cy="10.5" r="6.5" /><path d="m16 16 5 5" />
            </svg>
          </button>
        </form>
        <a routerLink="/compras" class="orders-link" routerLinkActive="active" ariaCurrentWhenActive="page">
          <small>Historial</small><strong>Mis compras</strong>
        </a>
        <a routerLink="/carrito" class="cart-link" routerLinkActive="active" ariaCurrentWhenActive="page">
          <svg width="27" height="27" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"
               stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <path d="M2 3h3l2.4 11a2 2 0 0 0 2 1.6h8.8a2 2 0 0 0 2-1.6L22 7H6" />
            <circle cx="10" cy="20" r="1" /><circle cx="18" cy="20" r="1" />
          </svg>
          Cesta <span>{{ shop.count() }}</span>
        </a>
      </div>
      <div class="site-nav">
        <nav aria-label="Navegación principal">
          <a routerLink="/categorias" routerLinkActive="active" ariaCurrentWhenActive="page"><span aria-hidden="true">☰</span> Categorías</a>
          <a routerLink="/" routerLinkActive="active" [routerLinkActiveOptions]="{exact: true}" ariaCurrentWhenActive="page">Inicio</a>
        </nav>
        <span>Tienda de demostración</span>
      </div>
    </header>
    <main>
      @if (shop.storageWarning()) {
        <p class="notice" role="alert">No se ha podido leer o guardar toda la información en este navegador.</p>
      }
      <router-outlet />
    </main>
    <footer><span>amazoff · Parodia no afiliada a Amazon</span><span>HiPo V - Gen AI</span></footer>
    <a routerLink="/carrito" class="floating-cart" routerLinkActive="active" ariaCurrentWhenActive="page"
       [attr.aria-label]="'Tu cesta: ' + shop.count() + (shop.count() === 1 ? ' artículo' : ' artículos')">
      @for (addition of [{ id: shop.cartAddition() }]; track addition.id) {
        <span class="floating-cart-icon" [class.floating-cart-bump]="addition.id > 0" aria-hidden="true">
          <svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
            <path d="M2 3h3l2.4 11a2 2 0 0 0 2 1.6h8.8a2 2 0 0 0 2-1.6L22 7H6" />
            <circle cx="10" cy="20" r="1" />
            <circle cx="18" cy="20" r="1" />
          </svg>
        </span>
        @if (addition.id > 0) {
          <span class="floating-cart-addition" aria-hidden="true">+1</span>
        }
      }
      <span class="floating-cart-count" aria-hidden="true">{{ shop.count() }}</span>
    </a>
  `,
})
export class App {
  protected readonly shop = inject(Shop);
  private readonly router = inject(Router);
  protected readonly searchQuery = toSignal(inject(ActivatedRoute).queryParamMap.pipe(
    map((params) => params.get('q') ?? ''),
  ), { initialValue: '' });

  protected search(value: string) {
    const query = value.trim();
    return this.router.navigate(['/categorias'], { queryParams: query ? { q: query } : {} });
  }
}
