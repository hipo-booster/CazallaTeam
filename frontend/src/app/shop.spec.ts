import { registerLocaleData } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import localeEs from '@angular/common/locales/es';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { App } from './app';
import { routes } from './app.routes';
import { Product, Shop } from './shop';

const products: Product[] = Array.from({ length: 8 }, (_, index) => ({
  id: index + 1,
  categoryId: 1,
  name: `Producto ${index + 1}`,
  description: 'Un producto ficticio',
  price: 10,
  icon: 'cup',
  color: '#EEEEEE',
}));

describe('Recorrido de la tienda', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    registerLocaleData(localeEs);
    localStorage.removeItem('orbit:cart');
    localStorage.removeItem('orbit:history');
    TestBed.configureTestingModule({
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    vi.restoreAllMocks();
  });

  function loadCatalog(harness: RouterTestingHarness) {
    http.expectOne('/api/products').flush(products);
    http.expectOne('/api/categories').flush([{ id: 1, name: 'Pausa', description: 'Rituales' }]);
    harness.detectChanges();
  }

  it('busca desde la cabecera y conserva el término al filtrar por categoría', async () => {
    const fixture = TestBed.createComponent(App);
    const root: HTMLElement = fixture.nativeElement;
    const router = TestBed.inject(Router);
    fixture.detectChanges();
    await router.navigateByUrl('/');
    http.expectOne('/api/products').flush(products);
    http.expectOne('/api/categories').flush([{ id: 1, name: 'Pausa', description: 'Rituales' }]);
    fixture.detectChanges();

    const search = root.querySelector<HTMLInputElement>('input[type="search"]')!;
    search.value = '  PRODUCTO 2  ';
    search.form!.requestSubmit();
    await fixture.whenStable();
    expect(router.url).toBe('/categorias?q=PRODUCTO%202');
    expect(Array.from(root.querySelectorAll('.product-card h3'), (heading) => heading.textContent))
      .toEqual(['Producto 2']);

    root.querySelector<HTMLAnchorElement>('.chips a[href^="/categorias/1"]')!.click();
    await fixture.whenStable();
    expect(router.url).toBe('/categorias/1?q=PRODUCTO%202');
    expect(root.querySelector('.product-card h3')?.textContent).toBe('Producto 2');

    search.value = 'sin coincidencias';
    search.form!.requestSubmit();
    await fixture.whenStable();
    expect(root.textContent).toContain('No encontramos productos para esta búsqueda.');
  });

  it('repite el +1 al añadir productos y mantiene el acceso flotante al navegar', async () => {
    const fixture = TestBed.createComponent(App);
    const root: HTMLElement = fixture.nativeElement;
    const router = TestBed.inject(Router);
    fixture.detectChanges();
    await router.navigateByUrl('/productos/1');
    http.expectOne('/api/products').flush(products);
    http.expectOne('/api/categories').flush([{ id: 1, name: 'Pausa', description: 'Rituales' }]);
    fixture.detectChanges();
    http.expectOne('/api/recommendations').flush({ productIds: [] });

    const cart = root.querySelector<HTMLAnchorElement>('.floating-cart');
    const add = root.querySelector<HTMLButtonElement>('.detail button');
    expect(cart?.getAttribute('aria-label')).toBe('Tu cesta: 0 artículos');
    expect(cart?.querySelector('.floating-cart-addition')).toBeNull();

    add?.click();
    fixture.detectChanges();
    http.expectOne('/api/recommendations').flush({ productIds: [] });
    const firstAddition = cart?.querySelector('.floating-cart-addition');
    expect(firstAddition?.textContent).toBe('+1');
    expect(cart?.getAttribute('aria-label')).toBe('Tu cesta: 1 artículo');
    expect(root.querySelector('.detail [role="status"]')?.textContent?.trim()).toBe('1 en tu cesta');

    add?.click();
    fixture.detectChanges();
    http.expectOne('/api/recommendations').flush({ productIds: [] });
    const secondAddition = cart?.querySelector('.floating-cart-addition');
    expect(secondAddition?.textContent).toBe('+1');
    expect(secondAddition).not.toBe(firstAddition);
    expect(cart?.getAttribute('aria-label')).toBe('Tu cesta: 2 artículos');

    cart?.click();
    await fixture.whenStable();
    http.expectOne('/api/recommendations').flush({ productIds: [] });
    fixture.detectChanges();
    expect(router.url).toBe('/carrito');
    expect(root.querySelector('.floating-cart')).toBe(cart);
    expect(cart?.getAttribute('aria-current')).toBe('page');

    TestBed.inject(Shop).setQuantity(1, 1);
    fixture.detectChanges();
    http.expectOne('/api/recommendations').flush({ productIds: [] });
    expect(cart?.getAttribute('aria-label')).toBe('Tu cesta: 1 artículo');
    expect(cart?.querySelector('.floating-cart-addition')).toBe(secondAddition);
  });

  it('limita el panel a cinco IDs conocidos y distintos, en orden', async () => {
    const harness = await RouterTestingHarness.create('/productos/1');
    loadCatalog(harness);
    const recommendation = http.expectOne('/api/recommendations');
    expect(recommendation.request.body).toEqual({
      context: 'PRODUCT_DETAIL', productId: 1, cartItems: [], purchaseHistory: [],
    });
    expect(harness.routeNativeElement?.textContent).toContain('Buscando recomendaciones');
    recommendation.flush({ productIds: [999, 8, 8, 6, 2, 5, 3, 7, 4] });
    harness.detectChanges();
    const names = Array.from(harness.routeNativeElement?.querySelectorAll('app-recommendations h3') ?? [])
      .map((heading) => heading.textContent?.trim());
    expect(names).toEqual(['Producto 8', 'Producto 6', 'Producto 2', 'Producto 5', 'Producto 3']);
  });

  it('confirma una compra, guarda solo IDs y cantidades y los envía en el carrito', async () => {
    const harness = await RouterTestingHarness.create('/pago');
    loadCatalog(harness);
    const shop = TestBed.inject(Shop);
    shop.add(2);
    harness.detectChanges();
    expect(harness.routeNativeElement?.querySelector('.review-items')?.textContent).toContain('Producto 2');
    const confirm = harness.routeNativeElement!.querySelector<HTMLButtonElement>('.summary .button')!;
    confirm.click();
    harness.detectChanges();
    expect(harness.routeNativeElement?.textContent).toContain('Procesando el pago simulado');
    expect(confirm.disabled).toBe(true);
    let orderRequest;
    await vi.waitFor(() => {
      orderRequest = http.expectOne('/api/orders');
      expect(orderRequest.request.body).toEqual({ items: [{ productId: 2, quantity: 1 }] });
      orderRequest.flush({ id: 31, total: 10, items: [{ productId: 2, quantity: 1, unitPrice: 10 }] });
    }, { timeout: 2500 });
    await vi.waitFor(() => {
      harness.detectChanges();
      expect(harness.routeNativeElement?.textContent).toContain('Pedido #31 confirmado');
    });
    expect(harness.routeNativeElement?.querySelector('a[href="/compras"]')).not.toBeNull();
    expect(JSON.parse(localStorage.getItem('orbit:history') ?? 'null')).toEqual([
      { items: [{ productId: 2, quantity: 1 }] },
    ]);
    expect(shop.cart()).toEqual([]);
    await harness.navigateByUrl('/compras');
    expect(harness.routeNativeElement?.querySelector('a[href="/productos/2"]')?.textContent)
      .toBe('Producto 2');
    await harness.navigateByUrl('/carrito');
    const recommendations = http.expectOne('/api/recommendations');
    expect(recommendations.request.body).toEqual({
      context: 'CART', cartItems: [], purchaseHistory: [{ items: [{ productId: 2, quantity: 1 }] }],
    });
    recommendations.flush({ productIds: [] });
    harness.detectChanges();
    expect(harness.routeNativeElement?.textContent).toContain('Aún no hay recomendaciones');
  });

  it('muestra las compras guardadas en orden, incluso si un producto ya no está en el catálogo', async () => {
    localStorage.setItem('orbit:history', JSON.stringify([
      { items: [{ productId: 999, quantity: 3 }, { productId: 2, quantity: 1 }] },
      { items: [{ productId: 1, quantity: 2 }] },
    ]));
    const harness = await RouterTestingHarness.create('/compras');
    loadCatalog(harness);
    const purchases = Array.from(harness.routeNativeElement?.querySelectorAll('.purchase-history > li') ?? []);
    expect(purchases).toHaveLength(2);
    expect(purchases[0].textContent).toContain('Producto #999');
    expect(purchases[0].textContent).toContain('Cantidad: 3');
    expect(purchases[0].querySelectorAll('a')).toHaveLength(1);
    expect(purchases[0].querySelector('a[href="/productos/2"]')?.textContent).toBe('Producto 2');
    expect(purchases[1].querySelector('a[href="/productos/1"]')?.textContent).toBe('Producto 1');
  });

  it('ofrece explorar el catálogo cuando no hay compras guardadas', async () => {
    const harness = await RouterTestingHarness.create('/compras');
    loadCatalog(harness);
    expect(harness.routeNativeElement?.textContent).toContain('Todavía no hay compras registradas');
    expect(harness.routeNativeElement?.querySelector('a[href="/categorias"]')).not.toBeNull();
  });

  it('mantiene disponible la compra si fallan las recomendaciones y conserva el carrito si falla el pedido', async () => {
    vi.spyOn(console, 'error').mockImplementation(() => {});
    localStorage.setItem('orbit:cart', JSON.stringify([{ productId: 3, quantity: 2 }]));
    const harness = await RouterTestingHarness.create('/carrito');
    loadCatalog(harness);
    http.expectOne('/api/recommendations').flush(null, { status: 503, statusText: 'Unavailable' });
    harness.detectChanges();
    expect(harness.routeNativeElement?.textContent).toContain('No se pudieron cargar las recomendaciones');
    expect(harness.routeNativeElement?.querySelector('a[href="/pago"]')).not.toBeNull();
    await harness.navigateByUrl('/pago');
    const shop = TestBed.inject(Shop);
    const checkout = shop.checkout();
    await vi.waitFor(() => {
      http.expectOne('/api/orders').flush(null, { status: 503, statusText: 'Unavailable' });
    }, { timeout: 2500 });
    await checkout;
    harness.detectChanges();
    expect(harness.routeNativeElement?.textContent).toContain('Tu cesta se conserva');
    expect(shop.cart()).toEqual([{ productId: 3, quantity: 2 }]);
    expect(localStorage.getItem('orbit:history')).toBeNull();
  });
});
