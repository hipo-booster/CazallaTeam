import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink, RouterLinkActive } from '@angular/router';
import { map } from 'rxjs';
import { ProductArt, ProductCard } from './product-card';
import { Shop } from './shop';

@Component({
  imports: [ProductArt, ProductCard, RouterLink, RouterLinkActive],
  template: `
    @if (home) {
      <section class="hero">
        <div class="hero-copy">
          <p class="eyebrow"><span class="dot"></span> El megamercado en modo off</p>
          <h1>De la A a la Z.<br /><em>Casi.</em></h1>
          <p>Encuentra algo para tu día a día. Aquí hasta el pago es de mentira.</p>
          <a class="button" routerLink="/categorias">Explorar el catálogo</a>
        </div>
        <svg class="hero-art" viewBox="0 0 400 320" fill="none" aria-hidden="true">
          <defs><pattern id="grid" width="22" height="22" patternUnits="userSpaceOnUse"><path d="M22 0H0V22" stroke="#fff9ee" stroke-opacity=".15" /></pattern></defs>
          <rect width="400" height="320" fill="url(#grid)" />
          <circle cx="200" cy="161" r="118" fill="#edb18e" />
          <circle cx="200" cy="161" r="94" stroke="#222e26" stroke-dasharray="2 7" opacity=".55" />
          <path d="M125 139l75-39 75 39v64l-75 39-75-39Z" fill="#263930" stroke="#fff9ee" stroke-width="2" stroke-linejoin="round" />
          <path d="M125 139l75 39 75-39m-75 39v64m-38-123 76 39" stroke="#fff9ee" stroke-width="2" stroke-linejoin="round" />
          <path d="M224 187a11 11 0 1 0 14 0m-7-7v10" stroke="#edb18e" stroke-width="3" stroke-linecap="round" />
          <circle cx="308" cy="83" r="8" fill="#fff9ee" /><circle cx="89" cy="234" r="7" fill="#fff9ee" />
        </svg>
      </section>
      @if (shelves().length) {
        <section class="category-shelves" aria-label="Categorías destacadas">
          @for (shelf of shelves(); track shelf.group.id) {
            <a class="category-tile" [routerLink]="['/categorias', shelf.group.id]">
              <h2>{{ shelf.group.name }}</h2>
              <div class="shelf-art">
                @for (item of shelf.products; track item.id) {
                  <app-product-art [product]="item" />
                }
              </div>
              <span>Ver categoría</span>
            </a>
          }
        </section>
      }
    }

    @let catalog = shop.catalog();
    <section class="catalog-section" aria-labelledby="catalog-title">
      @if (home) {
        <h2 id="catalog-title">Descubre el catálogo</h2>
      } @else {
        <h1 id="catalog-title">
          @if (query()) { Resultados para «{{ query() }}» } @else { {{ category()?.name ?? 'Categorías' }} }
        </h1>
        @if (category(); as selected) { <p>{{ selected.description }}</p> }
      }
      @if (catalog.state === 'loading') {
        <p role="status">Cargando catálogo…</p>
      } @else if (catalog.state === 'error') {
        <p role="alert">No se pudo cargar el catálogo. Vuelve a cargar la página para reintentar.</p>
      } @else {
        <nav class="chips" aria-label="Filtrar por categoría">
          <a routerLink="/categorias" routerLinkActive="current" [routerLinkActiveOptions]="{exact: true}"
             queryParamsHandling="preserve"
             [class.current]="home" ariaCurrentWhenActive="page">Todo</a>
          @for (group of catalog.categories; track group.id) {
            <a [routerLink]="['/categorias', group.id]" queryParamsHandling="preserve"
               routerLinkActive="current" ariaCurrentWhenActive="page">
              {{ group.name }}
            </a>
          }
        </nav>
        @if (categoryId() !== null && !category()) {
          <p role="status">No encontramos esa categoría.</p>
        } @else {
          @if (!home) {
            <p class="result-count">{{ products().length }} {{ products().length === 1 ? 'resultado' : 'resultados' }}</p>
          }
          <div class="product-grid">
            @for (product of products(); track product.id) {
              <app-product-card [product]="product" />
            } @empty { <p>{{ query() ? 'No encontramos productos para esta búsqueda.' : 'No hay productos en esta categoría.' }}</p> }
          </div>
        }
      }
    </section>
  `,
})
export class CatalogPage {
  private readonly route = inject(ActivatedRoute);
  protected readonly shop = inject(Shop);
  protected readonly home = this.route.snapshot.routeConfig?.path === '';
  protected readonly categoryId = toSignal(this.route.paramMap.pipe(map((params) => params.get('categoryId'))),
    { initialValue: null });
  protected readonly query = toSignal(this.route.queryParamMap.pipe(map((params) => params.get('q')?.trim() ?? '')),
    { initialValue: '' });
  protected readonly category = computed(() => {
    const catalog = this.shop.catalog();
    return catalog.state === 'ready'
      ? catalog.categories.find(({ id }) => String(id) === this.categoryId())
      : undefined;
  });
  protected readonly products = computed(() => {
    const catalog = this.shop.catalog();
    const categoryId = this.categoryId();
    if (catalog.state !== 'ready') return [];
    const query = this.query().toLocaleLowerCase('es');
    return catalog.products.filter((product) =>
      (categoryId === null || String(product.categoryId) === categoryId) &&
      (!query || `${product.name} ${product.description}`.toLocaleLowerCase('es').includes(query)),
    );
  });
  protected readonly shelves = computed(() => {
    const catalog = this.shop.catalog();
    if (catalog.state !== 'ready') return [];
    return catalog.categories.map((group) => ({
      group,
      products: catalog.products.filter((product) => product.categoryId === group.id).slice(0, 2),
    })).filter(({ products }) => products.length > 0).slice(0, 4);
  });
}
