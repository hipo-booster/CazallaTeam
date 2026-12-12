import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { catchError, firstValueFrom, forkJoin, map, of } from 'rxjs';

export interface Category {
  id: number;
  name: string;
  description: string;
}

export interface Product {
  id: number;
  categoryId: number;
  name: string;
  description: string;
  price: number;
  icon: string;
  color: string;
}

export interface Item {
  productId: number;
  quantity: number;
}

export interface Purchase {
  items: Item[];
}

export type RecommendationQuery = {
  cartItems: Item[];
  purchaseHistory: Purchase[];
} & ({ context: 'CART' } | { context: 'PRODUCT_DETAIL'; productId: number });

export interface RecommendationResponse {
  productIds: number[];
}

interface Order {
  id: number;
  total: number;
  items: Item[];
}

type Catalog =
  | { state: 'loading' }
  | { state: 'error' }
  | { state: 'ready'; products: Product[]; categories: Category[] };
type Payment = { state: 'idle' | 'pending' | 'error' } | { state: 'confirmed'; order: Order };

function isItem(value: unknown): value is Item {
  if (typeof value !== 'object' || value === null || !('productId' in value) || !('quantity' in value)) {
    return false;
  }
  return typeof value.productId === 'number' && Number.isSafeInteger(value.productId) &&
    value.productId > 0 && typeof value.quantity === 'number' && Number.isInteger(value.quantity) &&
    value.quantity > 0 && value.quantity <= 999;
}

function isItems(value: unknown): value is Item[] {
  return Array.isArray(value) && value.every(isItem);
}

function isHistory(value: unknown): value is Purchase[] {
  return Array.isArray(value) && value.every((purchase: unknown) =>
    typeof purchase === 'object' && purchase !== null && 'items' in purchase &&
    isItems(purchase.items) && purchase.items.length > 0);
}

@Injectable({ providedIn: 'root' })
export class Shop {
  private readonly http = inject(HttpClient);
  private readonly storageWarningState = signal(false);
  readonly storageWarning = this.storageWarningState.asReadonly();
  private readonly cartState = signal(this.load('cart', isItems, []));
  private readonly historyState = signal(this.load('history', isHistory, []));
  private readonly paymentState = signal<Payment>({ state: 'idle' });
  private readonly cartAdditionState = signal(0);
  readonly cart = this.cartState.asReadonly();
  readonly history = this.historyState.asReadonly();
  readonly payment = this.paymentState.asReadonly();
  readonly cartAddition = this.cartAdditionState.asReadonly();
  readonly catalog = toSignal<Catalog, Catalog>(
    forkJoin({
      products: this.http.get<Product[]>('/api/products'),
      categories: this.http.get<Category[]>('/api/categories'),
    }).pipe(
      map(({ products, categories }): Catalog => ({ state: 'ready', products, categories })),
      catchError((error: unknown) => {
        console.error('No se pudo cargar el catálogo', error);
        return of<Catalog>({ state: 'error' });
      }),
    ),
    { initialValue: { state: 'loading' } },
  );
  readonly count = computed(() => this.cart().reduce((sum, item) => sum + item.quantity, 0));
  readonly lines = computed(() => {
    const catalog = this.catalog();
    if (catalog.state !== 'ready') return [];
    return this.cart().map((item) => ({
      ...item,
      product: catalog.products.find(({ id }) => id === item.productId),
    }));
  });
  readonly total = computed(() =>
    this.lines().reduce((sum, line) => sum + Math.round((line.product?.price ?? 0) * 100) * line.quantity, 0) / 100,
  );
  readonly canCheckout = computed(() => {
    const lines = this.lines();
    return lines.length > 0 && lines.length <= 100 && lines.every((line) => line.product !== undefined);
  });

  add(productId: number) {
    const quantity = this.cart().find((item) => item.productId === productId)?.quantity ?? 0;
    this.setQuantity(productId, quantity + 1);
    if (quantity < 999) this.cartAdditionState.update((addition) => addition + 1);
  }

  setQuantity(productId: number, quantity: number) {
    const current = this.cart();
    const value = Math.min(999, quantity);
    const items = value <= 0
      ? current.filter((item) => item.productId !== productId)
      : current.some((item) => item.productId === productId)
        ? current.map((item) => item.productId === productId ? { productId, quantity: value } : item)
        : [...current, { productId, quantity: value }];
    this.cartState.set(items);
    this.save('cart', items);
    if (this.payment().state !== 'pending') this.paymentState.set({ state: 'idle' });
  }

  async checkout() {
    if (!this.canCheckout() || this.payment().state === 'pending') return;
    const items = this.cart();
    this.paymentState.set({ state: 'pending' });
    await new Promise<void>((resolve) => setTimeout(resolve, 750 + items.length * 150));
    try {
      const order = await firstValueFrom(this.http.post<Order>('/api/orders', { items }));
      const purchased = new Map(items.map(({ productId, quantity }) => [productId, quantity]));
      const remaining = this.cart().map((item) => ({
        ...item,
        quantity: item.quantity - (purchased.get(item.productId) ?? 0),
      })).filter(({ quantity }) => quantity > 0);
      const history = [{ items: order.items.map(({ productId, quantity }) => ({ productId, quantity })) },
        ...this.history()].slice(0, 20);
      this.cartState.set(remaining);
      this.save('cart', remaining);
      this.historyState.set(history);
      this.save('history', history);
      this.paymentState.set({ state: 'confirmed', order });
    } catch (error) {
      console.error('No se pudo confirmar el pedido', error);
      this.paymentState.set({ state: 'error' });
    }
  }

  recommend(query: RecommendationQuery) {
    return this.http.post<RecommendationResponse>('/api/recommendations', query, { timeout: 8000 });
  }

  private load<T>(key: string, isValid: (value: unknown) => value is T, fallback: T): T {
    try {
      const raw = localStorage.getItem(`orbit:${key}`);
      if (raw === null) return fallback;
      const value: unknown = JSON.parse(raw);
      if (!isValid(value)) throw new Error('Formato de datos no válido');
      return value;
    } catch (error) {
      console.error(`No se pudo leer ${key} del almacenamiento local`, error);
      this.storageWarningState.set(true);
      return fallback;
    }
  }

  private save(key: string, value: Item[] | Purchase[]) {
    try {
      localStorage.setItem(`orbit:${key}`, JSON.stringify(value));
    } catch (error) {
      console.error(`No se pudo guardar ${key} en el almacenamiento local`, error);
      this.storageWarningState.set(true);
    }
  }
}
