import { CurrencyPipe } from '@angular/common';
import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { map } from 'rxjs';
import { ProductArt } from './product-card';
import { Recommendations } from './recommendations';
import { RecommendationQuery, Shop } from './shop';

@Component({
  imports: [CurrencyPipe, ProductArt, Recommendations, RouterLink],
  template: `
    <a class="back-link" routerLink="/categorias">‹ Volver al catálogo</a>
    @if (product(); as item) {
      <section class="detail">
        <app-product-art [product]="item" />
        <div class="detail-info">
          <p class="eyebrow">Catálogo amazoff · Ref. {{ item.id }}</p>
          <h1>{{ item.name }}</h1>
          <p class="detail-price">{{ item.price | currency:'EUR':'symbol':'1.2-2':'es' }}</p>
          <h2>Sobre este producto</h2>
          <p>{{ item.description }}</p>
        </div>
        <aside class="summary buy-box" aria-label="Opciones de compra">
          <p class="detail-price">{{ item.price | currency:'EUR':'symbol':'1.2-2':'es' }}</p>
          <p class="availability">Disponible en el catálogo</p>
          <p class="muted">Entrega simulada · No se enviará ningún producto.</p>
          <button type="button" class="button" (click)="shop.add(item.id)"
                  [disabled]="quantity() >= 999 || shop.payment().state === 'pending'">
            Añadir a la cesta
          </button>
          <div role="status">
            @if (quantity(); as count) {
              <p class="muted">{{ count }} en <a routerLink="/carrito">tu cesta</a></p>
            }
          </div>
        </aside>
      </section>
      @if (query(); as request) { <app-recommendations [query]="request" /> }
    } @else {
      @switch (shop.catalog().state) {
        @case ('loading') { <p role="status">Cargando producto…</p> }
        @case ('error') { <p role="alert">No se pudo cargar el catálogo.</p> }
        @case ('ready') { <h1>Producto no encontrado</h1> }
      }
    }
  `,
})
export class ProductPage {
  protected readonly shop = inject(Shop);
  private readonly id = toSignal(inject(ActivatedRoute).paramMap.pipe(map((params) => params.get('id'))));
  protected readonly product = computed(() => {
    const catalog = this.shop.catalog();
    return catalog.state === 'ready' ? catalog.products.find(({ id }) => String(id) === this.id()) : undefined;
  });
  protected readonly quantity = computed(() =>
    this.shop.cart().find(({ productId }) => productId === this.product()?.id)?.quantity ?? 0,
  );
  protected readonly query = computed<RecommendationQuery | undefined>(() => {
    const product = this.product();
    return product && {
      context: 'PRODUCT_DETAIL',
      productId: product.id,
      cartItems: this.shop.cart(),
      purchaseHistory: this.shop.history(),
    };
  });
}
