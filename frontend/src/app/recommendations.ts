import { Component, computed, inject, input } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { catchError, map, of, startWith, switchMap } from 'rxjs';
import { ProductCard } from './product-card';
import { Product, RecommendationQuery, RecommendationResponse, Shop } from './shop';

type Result = { state: 'loading' | 'error' } | { state: 'ready'; response: RecommendationResponse };

export function resolveRecommendations(products: Product[], { productIds }: RecommendationResponse): Product[] {
  const byId = new Map(products.map((product) => [product.id, product]));
  return [...new Set(productIds)]
    .map((id) => byId.get(id))
    .filter((product) => product !== undefined)
    .slice(0, 5);
}

@Component({
  selector: 'app-recommendations',
  imports: [ProductCard],
  template: `
    <section class="recommendations" aria-labelledby="recommendations-title">
      <p class="eyebrow"><span class="dot"></span> Selección inteligente</p>
      <h2 id="recommendations-title">También te podría interesar</h2>
      @switch (result().state) {
        @case ('loading') { <p role="status">Buscando recomendaciones…</p> }
        @case ('error') { <p role="status">No se pudieron cargar las recomendaciones. Puedes seguir comprando.</p> }
        @case ('ready') {
          @if (products().length) {
            <div class="product-grid">
              @for (product of products(); track product.id) { <app-product-card [product]="product" /> }
            </div>
          } @else {
            <p role="status">Aún no hay recomendaciones para esta visita.</p>
          }
        }
      }
    </section>
  `,
})
export class Recommendations {
  private readonly shop = inject(Shop);
  readonly query = input.required<RecommendationQuery>();
  readonly result = toSignal<Result, Result>(
    toObservable(this.query).pipe(
      switchMap((query) => this.shop.recommend(query).pipe(
        map((response): Result => {
          if (!Array.isArray(response.productIds) ||
              !response.productIds.every((id) => Number.isSafeInteger(id) && id > 0)) {
            throw new Error('Respuesta de recomendaciones no válida');
          }
          return { state: 'ready', response };
        }),
        catchError((error: unknown) => {
          console.error('No se pudieron cargar las recomendaciones', error);
          return of<Result>({ state: 'error' });
        }),
        startWith<Result>({ state: 'loading' }),
      )),
    ),
    { initialValue: { state: 'loading' } },
  );
  readonly products = computed(() => {
    const result = this.result();
    const catalog = this.shop.catalog();
    return result.state === 'ready' && catalog.state === 'ready'
      ? resolveRecommendations(catalog.products, result.response)
      : [];
  });
}
