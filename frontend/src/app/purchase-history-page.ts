import { Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Shop } from './shop';

@Component({
  imports: [RouterLink],
  template: `
    <h1>Historial de compras</h1>
    @if (shop.history().length) {
      <p>Tus últimas compras de prueba en este navegador, de la más reciente a la más antigua.</p>
      @switch (shop.catalog().state) {
        @case ('loading') { <p role="status">Cargando los nombres de los productos…</p> }
        @case ('error') { <p role="alert">No se pudo cargar el catálogo. El historial muestra los números de producto.</p> }
      }
      @let products = productsById();
      <ol class="purchase-history">
        @for (purchase of shop.history(); track purchase) {
          <li class="summary">
            <ul class="cart-list">
              @for (item of purchase.items; track $index) {
                <li class="cart-line">
                  @if (products.get(item.productId); as product) {
                    <span class="cart-product"><a [routerLink]="['/productos', product.id]">{{ product.name }}</a></span>
                  } @else {
                    <span class="cart-product">Producto #{{ item.productId }}</span>
                  }
                  <span>Cantidad: {{ item.quantity }}</span>
                </li>
              }
            </ul>
          </li>
        }
      </ol>
    } @else {
      <div class="empty-state">
        <p>Todavía no hay compras registradas en este navegador.</p>
        <a class="button" routerLink="/categorias">Explorar la colección</a>
      </div>
    }
  `,
})
export class PurchaseHistoryPage {
  protected readonly shop = inject(Shop);
  protected readonly productsById = computed(() => {
    const catalog = this.shop.catalog();
    return new Map(catalog.state === 'ready' ? catalog.products.map((product) => [product.id, product]) : []);
  });
}
