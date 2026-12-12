INSERT INTO categories (id, name, description)
SELECT id, name, description FROM (VALUES
    (1, 'Escritorio', 'Ideas para un espacio de trabajo que inspire.'),
    (2, 'Pausa', 'Pequeños rituales para bajar el ritmo.'),
    (3, 'En movimiento', 'Objetos prácticos para llevar contigo.')
) AS seed(id, name, description)
WHERE NOT EXISTS (SELECT 1 FROM catalog_seed WHERE version = 1);

INSERT INTO products (id, category_id, name, description, price, icon, color)
SELECT id, category_id, name, description, price, icon, color FROM (VALUES
    (1, 1, 'Lámpara Alba', 'Luz suave y un brazo orientable para leer o trabajar sin deslumbramientos.', 49.90, 'lamp', '#EBD8BA'),
    (2, 1, 'Cuaderno Niebla', 'Un cuaderno punteado de tapa dura para ideas, listas y planes improvisados.', 12.50, 'notebook', '#D8DDD2'),
    (3, 2, 'Taza Bruma', 'Cerámica mate con un asa amplia para las mañanas tranquilas.', 16.90, 'cup', '#EAD4C8'),
    (4, 3, 'Mochila Terral', 'Mochila ligera con un bolsillo acolchado y espacio para lo esencial.', 59.00, 'bag', '#DFD9F0'),
    (5, 3, 'Botella Río', 'Botella de acero con cierre hermético para llevar en la bolsa.', 23.00, 'bottle', '#D5E4E2'),
    (6, 2, 'Vela Umbral', 'Una vela de cera vegetal con notas de cedro y naranja.', 19.50, 'candle', '#F3DFB9'),
    (7, 1, 'Reloj Senda', 'Reloj de escritorio sin tic-tac y con números fáciles de leer.', 29.90, 'clock', '#DFE3CB'),
    (8, 3, 'Auriculares Horizonte', 'Auriculares inalámbricos plegables para música en el trayecto.', 79.00, 'headphones', '#E7D7D1')
) AS seed(id, category_id, name, description, price, icon, color)
WHERE NOT EXISTS (SELECT 1 FROM catalog_seed WHERE version = 1);

INSERT INTO catalog_seed (version)
SELECT 1 WHERE NOT EXISTS (SELECT 1 FROM catalog_seed WHERE version = 1);

INSERT INTO categories (id, name, description)
SELECT id, name, description FROM (VALUES
    (4, 'Lectura', 'Accesorios para disfrutar de unas páginas más.'),
    (5, 'Cocina', 'Utensilios sencillos para preparar y compartir.'),
    (6, 'Aire libre', 'Compañeros para paseos, rutas y meriendas al sol.'),
    (7, 'Papelería creativa', 'Material para dibujar, escribir y probar ideas.'),
    (8, 'Rincones de casa', 'Detalles para dar luz y calidez a espacios pequeños.')
) AS seed(id, name, description)
WHERE NOT EXISTS (SELECT 1 FROM catalog_seed WHERE version = 2);

INSERT INTO products (id, category_id, name, description, price, icon, color)
SELECT id, category_id, name, description, price, icon, color FROM (VALUES
    (9, 2, 'Infusor Rocío', 'Infusor de acero con bandejita para dejarlo al servir.', 9.90, 'cup', '#DFE7D6'),
    (10, 4, 'Luz de lectura Lucero', 'Lámpara recargable de pinza con tres niveles de brillo.', 18.90, 'lamp', '#F2E2C7'),
    (11, 4, 'Diario de lectura Margen', 'Cuaderno guiado para anotar citas y próximas lecturas.', 13.50, 'notebook', '#E3D9EC'),
    (12, 4, 'Separadores Página', 'Estuche de tres marcapáginas magnéticos de papel ilustrado.', 7.50, 'box', '#EDD8CF'),
    (13, 4, 'Funda de libro Lino', 'Funda acolchada de algodón para proteger una novela en el bolso.', 16.00, 'bag', '#E0DDD0'),
    (14, 5, 'Jarra medidora Duna', 'Jarra de vidrio de medio litro con escala visible y pico vertedor.', 14.50, 'cup', '#D6E5E1'),
    (15, 5, 'Botella Acebuche', 'Aceitera de vidrio oscuro con boquilla antigoteo.', 17.90, 'bottle', '#DEE3C5'),
    (16, 5, 'Temporizador Punto', 'Temporizador mecánico de cocina con escala de hasta una hora.', 12.90, 'clock', '#F1DCBF'),
    (17, 5, 'Tarjetas Recetario', 'Caja de fichas para guardar recetas y sus pequeñas variaciones.', 11.00, 'box', '#EBD9D0'),
    (18, 6, 'Mochila Pinar', 'Mochila plegable de quince litros con bolsillos laterales de malla.', 34.90, 'bag', '#D9E3CB'),
    (19, 6, 'Termo Cumbre', 'Termo de medio litro con tapa que sirve de vaso.', 27.50, 'bottle', '#D3E2EA'),
    (20, 6, 'Farol de campamento Ocaso', 'Farol recargable de luz cálida con asa para colgar.', 26.00, 'lamp', '#F4DEC2'),
    (21, 6, 'Fiambrera Prado', 'Caja con dos compartimentos para llevar el almuerzo al parque.', 19.90, 'box', '#DFE7D6'),
    (22, 7, 'Bloc Acuarela', 'Bloc de papel de grano fino para acuarela y gouache.', 15.90, 'notebook', '#DCE5ED'),
    (23, 7, 'Estuche Marea', 'Estuche enrollable de lona con doce espacios para lápices.', 13.90, 'bag', '#E5DCEE'),
    (24, 7, 'Lápices Trazo', 'Caja de seis lápices de grafito de distintas durezas.', 10.50, 'box', '#E6DFD3'),
    (25, 7, 'Cuaderno Fábula', 'Cuaderno en blanco que se abre en plano para dibujar a doble página.', 14.90, 'notebook', '#EFDAD6'),
    (26, 8, 'Lámpara Nido', 'Lámpara de sobremesa con pantalla de tela y luz difusa.', 42.00, 'lamp', '#EBD9C6'),
    (27, 8, 'Vela Arcilla', 'Vela de notas florales en un vaso de cerámica reutilizable.', 21.50, 'candle', '#E9D8D6'),
    (28, 8, 'Reloj Claro', 'Reloj de pared silencioso con esfera de madera clara.', 32.90, 'clock', '#DFE4D3'),
    (29, 8, 'Caja Refugio', 'Caja de madera con tapa deslizante para guardar llaves y otros objetos pequeños.', 22.00, 'box', '#E8DEC9')
) AS seed(id, category_id, name, description, price, icon, color)
WHERE NOT EXISTS (SELECT 1 FROM catalog_seed WHERE version = 2)
    AND EXISTS (SELECT 1 FROM categories WHERE id = seed.category_id);

INSERT INTO catalog_seed (version)
SELECT 2 WHERE NOT EXISTS (SELECT 1 FROM catalog_seed WHERE version = 2);
