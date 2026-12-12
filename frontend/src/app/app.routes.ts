import { Routes } from '@angular/router';

import { CartPage } from './cart-page';
import { CatalogPage } from './catalog-page';
import { CheckoutPage } from './checkout-page';
import { ProductPage } from './product-page';
import { PurchaseHistoryPage } from './purchase-history-page';

export const routes: Routes = [
  { path: '', component: CatalogPage, title: 'amazoff · Tienda', pathMatch: 'full' },
  { path: 'categorias', component: CatalogPage, title: 'Categorías · amazoff' },
  { path: 'categorias/:categoryId', component: CatalogPage, title: 'Categoría · amazoff' },
  { path: 'productos/:id', component: ProductPage, title: 'Producto · amazoff' },
  { path: 'carrito', component: CartPage, title: 'Tu cesta · amazoff' },
  { path: 'pago', component: CheckoutPage, title: 'Pago simulado · amazoff' },
  { path: 'compras', component: PurchaseHistoryPage, title: 'Historial de compras · amazoff' },
  { path: '**', redirectTo: '' },
];
