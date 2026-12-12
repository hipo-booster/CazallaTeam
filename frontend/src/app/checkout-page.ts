import { CurrencyPipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Shop } from './shop';

@Component({
  imports: [CurrencyPipe, RouterLink],
  template: `
    <a class="back-link" routerLink="/carrito">‹ Volver a la cesta</a>
    @let payment = shop.payment();
    @if (payment.state === 'confirmed') {
      <section class="checkout-panel">
        <p class="eyebrow"><span class="dot"></span> Compra completada</p>
        <h1>¡Gracias por tu pedido!</h1>
        <p role="status">Pedido #{{ payment.order.id }} confirmado por {{ payment.order.total | currency:'EUR':'symbol':'1.2-2':'es' }}.</p>
        <a class="button" routerLink="/categorias">Seguir explorando</a>
        <p class="muted"><a routerLink="/compras">Ver mi historial de compras</a></p>
      </section>
    } @else {
      <header class="checkout-heading">
        <p class="eyebrow">Compra de demostración</p>
        <h1>Finalizar compra</h1>
      </header>
      @if (payment.state === 'error') {
        <p class="notice" role="alert">No se pudo confirmar el pedido. Tu cesta se conserva; puedes volver a intentarlo.</p>
      }
      <div class="checkout-layout">
        <ol class="checkout-steps">
          <li class="checkout-step">
            <h2>Entrega</h2>
            <p>Entrega simulada. No se enviará ningún producto ni se pedirá una dirección.</p>
          </li>
          <li class="checkout-step">
            <h2>Método de pago</h2>
            <p>Pago de prueba. No pedimos datos bancarios ni realizamos cargos.</p>
          </li>
          <li class="checkout-step">
            <h2>Revisa los artículos</h2>
            @if (shop.lines().length) {
              <ul class="review-items">
                @for (line of shop.lines(); track line.productId) {
                  <li><strong>{{ line.product?.name ?? 'Producto no disponible' }}</strong><span>× {{ line.quantity }}</span></li>
                }
              </ul>
              <a routerLink="/carrito">Editar cesta</a>
            } @else if (shop.catalog().state === 'loading') {
              <p role="status">Cargando tu cesta…</p>
            } @else if (shop.catalog().state === 'error') {
              <p role="alert">No se pudo cargar la cesta.</p>
            } @else {
              <p>Tu cesta está vacía.</p>
            }
          </li>
        </ol>
        <aside class="summary">
          <h2>Resumen del pedido</h2>
          @if (shop.canCheckout() || payment.state === 'pending') {
            <p class="subtotal"><span>Artículos ({{ shop.count() }})</span><strong>{{ shop.total() | currency:'EUR':'symbol':'1.2-2':'es' }}</strong></p>
            <p class="subtotal order-total"><span>Total del pedido</span><strong>{{ shop.total() | currency:'EUR':'symbol':'1.2-2':'es' }}</strong></p>
            <button type="button" class="button" [disabled]="payment.state === 'pending'" (click)="shop.checkout()">
              Confirmar pedido de prueba
            </button>
            @if (payment.state === 'pending') { <p class="muted" role="status">Procesando el pago simulado…</p> }
          } @else if (shop.catalog().state !== 'loading') {
            <p>Vuelve a tu cesta para revisar los productos antes de continuar.</p>
          }
        </aside>
      </div>
    }
  `,
})
export class CheckoutPage {
  protected readonly shop = inject(Shop);
}
