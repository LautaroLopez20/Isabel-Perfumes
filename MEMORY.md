Isabel Perfumes - MEMORY.md
============================

2026-12-16 | Etapa 1 — refactor arquitectónico (completada)

Producto (comprimido):
- Presentación = registro independiente; cada ml es un registro.
- Oferta derivada de precio_oferta; sin booleano oferta.
- Stock unidades; stock=0 ⇒ agotado, sin botón contacto.
- Badges: Oferta > Nuevo > Destacado; "Réplica" solo ficha.
- Orden catálogo: disponibles primero; destacados → nuevos → recientes.
- Máx 8 destacados/home, 5 imágenes por perfume.
- Import: preview obligatoria, upsert id/nombre+marca+presentación, solo filas válidas, sin imágenes.
- Un solo admin; sesión hasta cierre; sin recuperación contraseña.
- ARS BigDecimal, sin centavos; formato $15.000.

- Diseño: estética editorial cálida; paleta crema/arena/carbón; Fraunces (títulos) + Inter (texto); logo, fotos y datos de contacto placeholders configurables desde el admin.

- Casos: CSV `;` y `,` con/sin BOM; precios `$15.000,50`; BigDecimal never double; fila ambiguo nombre+marca+ml = ERROR, nunca adivinar; imágenes no viajan import/export; stock nunca negativo; sin recuperación contraseña sin pedido; fuera de alcance: deploy, SEO, analítica, carrito, pagos, envíos.

Etapa 1 — refactor arquitectónico (completada):
- Paquetes: security, settings, media, admin; common hoja (sin features).
- Imagen en agregado catalog; media adaptador puro Cloudinary.
- Perfume encapsulado (sin setters escalares): invariantes img (máx 5, principal única, orden) y updateDetails atómico.
- PerfumeRules única fuente: modo excepción (CRUD) y acumulación (import).
- Borrado Cloudinary solo después commit (ImageDeletionEvent + @TransactionalEventListener AFTER_COMMIT).
- Read models CQRS: PublicPerfumeQueryService y AdminPerfumeQueryService con paginación/orden SQL y carga por lote; migración V4 índices.
- Guardarraíl ArchitectureTest (ArchUnit programático; engine JUnit 5 no descubre tests en este entorno).
- Tests integración usa PostgreSQL docker-compose (Testcontainers 1.21 no conecta Docker 29).
- Estado verificado: mvn test 273 verdes; npm run build verde.