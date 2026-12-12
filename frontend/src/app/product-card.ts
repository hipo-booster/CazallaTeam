import { CurrencyPipe } from '@angular/common';
import { Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Product } from './shop';

@Component({
  selector: 'app-product-art',
  template: `
    <div class="product-art" [style.background-color]="product().color" aria-hidden="true">
      <svg viewBox="0 0 160 160" fill="none" stroke="currentColor" stroke-width="4" stroke-linecap="round" stroke-linejoin="round">
        <circle cx="80" cy="80" r="63" stroke-width="1" opacity=".22" />
        @switch (product().icon) {
          @case ('lamp') { <path d="M50 126h59m-28 0v-21L62 82l20-31m-6 28 34 21 5-24-20-13zM85 50a6 6 0 1 1-12 0 6 6 0 0 1 12 0Z" /> }
          @case ('notebook') { <path d="m49 118 6-84h59v91H58q-12 0-9-7Zm1-3q3-5 11-5h53M70 34l-5 76m16-52h20m-21 12h16" /> }
          @case ('cup') { <path d="M43 69h62v25a24 24 0 0 1-24 24H67a24 24 0 0 1-24-24Zm62 7h8a12 12 0 0 1 0 24h-8M35 126h92M67 56c10-8-7-11-1-20m18 19c10-8-7-11-1-20" /> }
          @case ('bag') { <path d="M47 64q0-20 21-20h24q21 0 21 20l5 52q0 10-10 10H52q-10 0-10-10Zm22-20v-6a11 11 0 0 1 22 0v6M58 87h44v26H58zm0 8h44" /> }
          @case ('bottle') { <path d="M67 36h26v15H67zm3 15v11L58 75v45q0 6 6 6h32q6 0 6-6V75L90 62V51M58 95h44" /> }
          @case ('candle') { <path d="M57 69h46v52q0 5-5 5H62q-5 0-5-5zm23 0v-8m0-4c-15-1-12-15 2-27 2 10 14 24-2 27ZM65 91h30v21H65z" /> }
          @case ('clock') { <circle cx="80" cy="77" r="42" /><path d="M80 52v26l18 11m-44 21-7 13m59-13 7 13" /> }
          @case ('headphones') { <path d="M44 91V75a36 36 0 0 1 72 0v16M53 80h7v38h-8q-13 0-13-13V93q0-13 14-13Zm54 0h-7v38h8q13 0 13-13V93q0-13-14-13Z" /> }
          @default { <path d="M49 58h62v55H49zm0 12 31 16 31-16M80 86v27" /> }
        }
      </svg>
    </div>
  `,
})
export class ProductArt {
  readonly product = input.required<Product>();
}

@Component({
  selector: 'app-product-card',
  imports: [ProductArt, RouterLink, CurrencyPipe],
  template: `
    <a class="product-card" [routerLink]="['/productos', product().id]">
      <app-product-art [product]="product()" />
      <div class="card-caption">
        <h3>{{ product().name }}</h3>
        <p class="card-price">{{ product().price | currency:'EUR':'symbol':'1.2-2':'es' }}</p>
        <span class="card-action">Ver producto <span aria-hidden="true">›</span></span>
      </div>
    </a>
  `,
})
export class ProductCard {
  readonly product = input.required<Product>();
}
