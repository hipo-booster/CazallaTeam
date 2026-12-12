import { CurrencyPipe } from '@angular/common';
import { Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ProductArt } from './product-card';
import { Recommendations } from './recommendations';
import { RecommendationQuery, Shop } from './shop';

@Component({
  imports: [CurrencyPipe, ProductArt, Recommendations, RouterLink],
  template: `
    @switch (shop.catalog().state) {
      @case ('loading') { <h1>Tu cesta</h1><p role="status">Cargando cesta…</p> }
      @case ('error') { <h1>Tu cesta</h1><p role="alert">No se pudo cargar la cesta. Tus artículos siguen guardados en este navegador.</p> }
      @case ('ready') {
        @if (shop.lines().length) {
          <div class="cart-layout">
            <section class="cart-panel" aria-labelledby="cart-title">
              <div class="cart-heading"><h1 id="cart-title">Tu cesta</h1><span>Precio unitario</span></div>
              <ul class="cart-list">
              @for (line of shop.lines(); track line.productId) {
                <li class="cart-line">
                  @if (line.product; as product) {
                    <app-product-art [product]="product" />
                    <div class="cart-product">
                      <a [routerLink]="['/productos', product.id]">{{ product.name }}</a>
                      <p class="availability">Disponible en el catálogo</p>
                      <div class="cart-controls">
                        <div class="quantity">
                          <button type="button" [attr.aria-label]="'Reducir cantidad de ' + product.name"
                                  [disabled]="pending()" (click)="shop.setQuantity(line.productId, line.quantity - 1)">−</button>
                          <span>{{ line.quantity }}</span>
                          <button type="button" [attr.aria-label]="'Aumentar cantidad de ' + product.name"
                                  [disabled]="pending() || line.quantity >= 999"
                                  (click)="shop.setQuantity(line.productId, line.quantity + 1)">+</button>
                        </div>
                        <button type="button" class="text-button" [disabled]="pending()"
                                (click)="shop.setQuantity(line.productId, 0)">Quitar</button>
                      </div>
                    </div>
                    <strong class="cart-price">{{ product.price | currency:'EUR':'symbol':'1.2-2':'es' }}</strong>
                  } @else {
                    <p class="cart-product">Producto #{{ line.productId }} no disponible</p>
                    <button type="button" class="text-button" [disabled]="pending()"
                            (click)="shop.setQuantity(line.productId, 0)">Quitar</button>
                  }
                </li>
              }
              </ul>
            </section>
            <aside class="summary">
              <h2>Resumen de la cesta</h2>
              <p class="muted">{{ shop.count() }} {{ shop.count() === 1 ? 'artículo' : 'artículos' }}</p>
              <p class="subtotal"><span>Subtotal</span><strong>{{ shop.total() | currency:'EUR':'symbol':'1.2-2':'es' }}</strong></p>
              @if (pending()) {
                <a class="button" routerLink="/pago">Ver estado del pago</a>
              } @else if (shop.canCheckout()) {
                <a class="button" routerLink="/pago">Tramitar pedido</a>
              } @else {
                <p>Quita los productos no disponibles y deja como máximo 100 productos distintos para continuar.</p>
              }
              <p class="muted">Compra de demostración. No se realizará ningún cargo.</p>
            </aside>
          </div>
        } @else {
          <div class="empty-state">
            <h1>Tu cesta está vacía</h1>
            <p>Todavía no has añadido productos.</p>
            <a class="button" routerLink="/categorias">Seguir comprando</a>
          </div>
        }
        <app-recommendations [query]="query()" />
      }
    }
  `,
})
export class CartPage {
  protected readonly shop = inject(Shop);
  protected readonly pending = computed(() => this.shop.payment().state === 'pending');
  protected readonly query = computed<RecommendationQuery>(() => ({
    context: 'CART', cartItems: this.shop.cart(), purchaseHistory: this.shop.history(),
  }));
}
