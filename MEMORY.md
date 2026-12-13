# MEMORY.md

Registro vivo de decisiones, aprendizajes y casos a tener en cuenta.
Mantenerlo corto; el detalle completo vive en `SPEC.md`.

## Decisiones de producto

- Catálogo puramente visual: sin carrito, pagos ni envíos; conversión por WhatsApp/Instagram.
- Cada presentación (ml) es un registro independiente (una card por formato). Se aceptó la duplicación por simplicidad; la agrupación se descartó y NO se agregó el campo `grupo`.
- Réplica: booleano. La marca del original va en `marca`. Badge solo en la ficha, filtrable.
- Oferta: `precio` + `precio_oferta` por presentación; no existe booleano `oferta`.
- Stock en unidades (no booleano). Agotado = 0. Métricas: total, agotados, unidades.
- Etiquetas manuales: destacado y nuevo. Prioridad de badges: Oferta > Nuevo > Destacado.
- Agotados: visibles, siempre al final del catálogo y sin botón de contacto.
- Home: hasta 8 destacados. Catálogo: "Cargar más" en tandas de 24.

## Decisiones estructurales

- Stack elegido por el usuario: Angular + Spring Boot (Maven) + JPA/Hibernate + PostgreSQL + Cloudinary.
- Una sola app Angular con admin lazy en `/admin`; PrimeNG en admin, Tailwind/SCSS en público.
- PostgreSQL local vía Docker (Docker disponible). Maven corre sobre JDK 21 aunque el PATH tenga Java 25.
- Migraciones con Flyway; Hibernate en `validate`.
- Import/export JSON/CSV con preview obligatoria y upsert por `id` o `nombre+marca+ml`.
- Seguridad: un solo admin, sesión de cookie hasta cerrarla, sin recuperación de contraseña.

## Diseño

- Estética editorial cálida: crema, arena y carbón; Fraunces + Inter.
- Logo, fotos y datos de contacto: placeholders configurables desde el admin.

## Casos a tener en cuenta

- Import: fila ambigua (mismo nombre+marca+ml) = ERROR, nunca adivinar.
- Precios: `BigDecimal`, nunca `double`; parser tolerante a formato es-AR (`$15.000,50`).
- CSV es-AR: soportar delimitador `;` y `,`, UTF-8 con o sin BOM.
- Imágenes no viajan en import/export: se cargan después desde el admin.
- `stock` nunca negativo.
- No implementar "recuperar contraseña" sin pedido explícito.
- Fuera de alcance: deploy, SEO, analítica, carrito, pagos, envíos.
