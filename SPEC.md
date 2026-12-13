# SPEC.md — Isabel Perfumes MVP

> Especificación técnica y de producto del MVP.
> Estado: aprobada para implementación · Última actualización: 2026-12-11

## 1. Contexto y objetivo

Isabel Perfumes es una perfumería que vende con retiro en persona. El MVP es un
catálogo digital puramente visual: sin carrito, sin pasarela de pagos y sin envíos.
La conversión se deriva a WhatsApp (mensaje prearmado por producto) e Instagram.

Objetivo: publicar el catálogo, administrarlo sin conocimientos técnicos y recibir
consultas por WhatsApp.

## 2. Alcance

### Incluido
- 3 vistas públicas: Inicio, Catálogo con filtros y Ficha de perfume.
- Panel de administración privado en `/admin`.
- CRUD de perfumes, stock en unidades, etiquetas, fotos en Cloudinary.
- Import/export JSON y CSV con vista previa.
- Configuración global: WhatsApp, Instagram, dirección, horarios, texto de retiro
  y textos del home.
- Responsive: sitio público y admin (admin mobile-first, usable en desktop).

### Excluido (MVP)
Carrito, pagos, envíos, agrupación de presentaciones, despliegue/hosting/dominio,
SEO, analítica, recuperación de contraseña, importación de fotos por ZIP,
favoritos, reseñas y múltiples usuarios administradores.

## 3. Stack

| Capa | Tecnología |
|------|------------|
| Frontend | Angular (última estable), PrimeNG en admin, Tailwind + SCSS en público |
| Tipografías | Fraunces (títulos) e Inter (texto) |
| Backend | Spring Boot + Maven, Java 21 |
| Persistencia | JPA/Hibernate sobre PostgreSQL |
| Migraciones | Flyway (`ddl-auto=validate`) |
| Imágenes | Cloudinary (servicio externo) |
| Base de datos local | PostgreSQL vía Docker Compose |

## 4. Arquitectura

```
D:\Proyectos\Isabel perfumes\
├── backend/            # Spring Boot + Maven
├── frontend/           # Angular: público + admin lazy en /admin
├── docker-compose.yml  # PostgreSQL local
└── README.md
```

- Una sola app Angular con el admin cargado por rutas lazy y protegido por guard.
- API REST bajo `/api/public/**`, `/api/admin/**` y `/api/auth/**`.
- En desarrollo, el dev server de Angular hace proxy de `/api` al backend
  (evita CORS).
- Variables de entorno principales: `DB_URL`, `DB_USER`, `DB_PASSWORD`,
  `ADMIN_USERNAME`, `ADMIN_PASSWORD`, `CLOUDINARY_URL`.

## 5. Modelo de datos

### `perfume`
| Campo | Tipo | Reglas |
|-------|------|--------|
| `id` | BIGINT PK | |
| `nombre` | VARCHAR | obligatorio |
| `marca` | VARCHAR | obligatorio; si es réplica, es la marca del original |
| `replica` | BOOLEAN | default false |
| `descripcion` | TEXT | opcional |
| `familia_olfativa_id` | FK | obligatorio |
| `genero` | ENUM | HOMBRE / MUJER / UNISEX |
| `presentacion_ml` | INT | > 0, numérico |
| `concentracion` | ENUM | EDT / EDP / PARFUM, opcional |
| `precio` | NUMERIC(12,2) | obligatorio, ARS |
| `precio_oferta` | NUMERIC(12,2) | opcional; si existe debe ser menor a `precio` |
| `stock` | INT | >= 0, default 0 |
| `destacado` | BOOLEAN | default false |
| `nuevo` | BOOLEAN | default false |
| `piramide_olfativa` | TEXT | texto único |
| `created_at` / `updated_at` | TIMESTAMP | |

### `imagen`
`id`, `perfume_id` (FK, cascade), `url`, `public_id` (Cloudinary), `orden`, `principal`.
Máximo 1 principal + 4 adicionales por perfume.

### `familia_olfativa`
`id`, `nombre` único. Gestionable desde el admin. Semilla inicial: Cítrica, Floral,
Amaderada, Oriental/Ambarada, Fougère, Chipre, Aromática, Frutal, Gourmand.

### `admin_user`
`id`, `username` único, `password_hash` (BCrypt).

### `configuracion` (fila única)
`whatsapp`, `instagram`, `direccion`, `horarios`, `texto_retiro`,
`hero_titulo`, `hero_subtitulo`, `sobre_texto`.

## 6. Reglas de negocio

1. **Cada presentación (ml) es un registro independiente**: cada formato tiene su
   propia card, precio, stock y fotos. No hay agrupación.
2. **Agotado**: `stock = 0`. El público muestra "Agotado" y **no muestra botón de
   contacto**.
3. **Orden del catálogo** (siempre): disponibles primero, luego agotados. Dentro de
   cada grupo: destacados → nuevos → más recientes.
4. **Oferta** se deriva de `precio_oferta` (no existe booleano `oferta`).
   Prioridad de badges en card: Oferta > Nuevo > Destacado. El badge "Réplica" es
   discreto y solo en la ficha.
5. **Precio**: obligatorio, ARS, formato `$15.000`. Si hay oferta se muestra el
   precio original tachado y el de oferta.
6. **Filtro "disponible"**: desactivado por defecto.
7. **Home**: máximo 8 destacados, orden por fecha de creación descendente.
8. **Catálogo**: "Cargar más" en tandas de 24.
9. **Filtros públicos**: familia olfativa, género, marca, disponible, en oferta,
   réplica + buscador por nombre.
10. **WhatsApp**: número global configurable; mensaje prearmado con nombre,
    presentación, precio vigente y marca. Instagram como enlace secundario.
11. **Fotos**: se cargan después de crear el perfume, desde la sección
    "Perfumes/Stock" del admin, con filtro "sin foto". Subida múltiple.
12. **Etiquetas** `destacado` y `nuevo`: toggles manuales.
13. **Métricas del admin**: total de perfumes, perfumes agotados y total de unidades.

## 7. Sitio público

### Inicio
Hero con textos editables, hasta 8 destacados, bloque de marca ("Sobre Isabel
Perfumes") y CTA a WhatsApp/Instagram. Logo provisorio tipográfico hasta tener uno.

### Catálogo
Filtros + buscador, grilla de cards, "Cargar más" (24). Estado de filtros reflejado
en la URL. Card: foto, nombre, marca, ml, precio (u oferta), badges, "Agotado".

### Ficha
Galería (principal + 4), nombre, marca, badges, descripción, pirámide olfativa,
familia, género, presentación, concentración, precio, estado de stock y botón
WhatsApp con mensaje prearmado. Sin botón si está agotado.

## 8. Panel de administración (`/admin`)

- Login de un único administrador. Sesión hasta cerrarla (cookie de sesión).
  Sin recuperación de contraseña. Cambio de contraseña dentro del panel.
- Dashboard de métricas.
- Tabla de perfumes: búsqueda, filtros (familia, género, stock, con/sin foto),
  paginación, edición inline de stock, toggles destacado/nuevo, eliminar con
  confirmación.
- Formulario crear/editar perfume.
- Gestión de fotos por perfume: subir (múltiple), marcar principal, reordenar,
  eliminar.
- Import/export.
- Familias olfativas.
- Configuración global.
- UI mobile-first y funcional en desktop, con PrimeNG.

## 9. Import / export

- **JSON**: formato canónico, todas las columnas.
- **CSV**: una fila por perfume, columnas: id (opcional), nombre, marca, replica,
  descripcion, familia, genero, presentacion_ml, concentracion, precio,
  precio_oferta, stock, destacado, nuevo, piramide_olfativa.
- Acepta delimitador `,` o `;`, UTF-8 (con o sin BOM). Booleanos `true/false`,
  `si/no`, `1/0`. Precios tolerantes a `$`, separador de miles y decimales.
- **Vista previa obligatoria** antes de confirmar: estado por fila
  (CREAR / ACTUALIZAR / ERROR) con mensaje.
- Upsert: por `id` si la fila lo trae; si no, por `nombre + marca +
  presentacion_ml`. Si hay ambigüedad, la fila es ERROR.
- Se importan solo las filas válidas tras confirmación.
- Las imágenes **no** se importan. El export las incluye como referencia.

## 10. Seguridad

- Spring Security con sesión HTTP: cookie `HttpOnly`, `SameSite=Strict`.
- Contraseña con BCrypt. Límite de intentos de login.
- Sin recuperación de contraseña en el MVP.
- Todos los endpoints `/api/admin/**` y `/api/auth/**` (salvo login) requieren
  sesión autenticada.

## 11. Diseño

- Estética editorial, cálida y minimalista.
- Paleta: crema, arena y negro carbón (definidos como variables CSS).
- Tipografías: Fraunces (display) e Inter (texto).
- Mucho aire, líneas finas, etiquetas en mayúsculas pequeñas, jerarquía serif.
- Datos de contacto, logo y fotos: placeholders editables hasta tener los reales.

## 12. API (esquema)

**Público**
- `GET /api/public/config`
- `GET /api/public/familias`
- `GET /api/public/marcas`
- `GET /api/public/perfumes?search&familiaId&genero&marca&disponible&oferta&replica&page&size`
- `GET /api/public/perfumes/destacados?limit=8`
- `GET /api/public/perfumes/{id}`

**Auth**
- `POST /api/auth/login` · `POST /api/auth/logout` · `GET /api/auth/me`
- `PUT /api/auth/password`

**Admin**
- `GET /api/admin/metricas`
- `GET|POST|PUT|DELETE /api/admin/perfumes[/{id}]`
- `PATCH /api/admin/perfumes/{id}/stock`
- `PATCH /api/admin/perfumes/{id}/etiquetas`
- `POST /api/admin/perfumes/{id}/imagenes` (multipart)
- `DELETE /api/admin/imagenes/{id}`
- `PUT /api/admin/perfumes/{id}/imagenes/orden`
- `GET|POST|PUT|DELETE /api/admin/familias`
- `GET|PUT /api/admin/configuracion`
- `POST /api/admin/import/preview` · `POST /api/admin/import/commit`
- `GET /api/admin/export?format=json|csv`

## 13. Fases de implementación

| # | Fase | Entregable |
|---|------|------------|
| 1 | Andamiaje | Repo, docker-compose, Spring Boot, Angular + PrimeNG + Tailwind + fuentes, proxy |
| 2 | Modelo de datos | Flyway, entidades, repositorios, semillas |
| 3 | Seguridad | Login por sesión, guard, interceptor, layout admin |
| 4 | Admin backend | CRUD, stock inline, métricas, familias, configuración |
| 5 | Imágenes | Cloudinary: subida múltiple, principal/orden, borrado |
| 6 | Import/export | Parsers, preview, commit, export JSON/CSV |
| 7 | Admin frontend | Todas las pantallas del panel |
| 8 | API pública | Filtros, orden, búsqueda, paginación, destacados, detalle |
| 9 | Público frontend | Inicio, catálogo, ficha, WhatsApp, identidad visual |
| 10 | Pulido | Datos demo, estados vacíos/error, responsive, pruebas, README |

## 14. Criterios de aceptación

1. El público navega, filtra, busca y ve fichas; los agotados quedan siempre al
   final y sin botón de contacto.
2. El botón de WhatsApp abre el chat con mensaje prearmado correcto.
3. El admin requiere login; sin sesión no se accede a ninguna pantalla ni API.
4. CRUD completo, stock inline, toggles y borrado con confirmación funcionan.
5. Fotos: hasta 5 por perfume, principal + orden, filtro "sin foto".
6. Import con preview e importación de filas válidas; export JSON/CSV.
7. Métricas correctas: total, agotados, unidades.
8. Los cambios de configuración se reflejan en el sitio público.
9. Sitio público y admin usables en mobile y desktop.

## 15. Dependencias

- Credenciales de Cloudinary (cuenta del usuario) al llegar a la fase 5.
- Datos reales de contacto, logo y fotos: placeholders hasta tenerlos.
- Despliegue fuera de alcance: el MVP corre localmente con `docker compose` +
  `mvn spring-boot:run` + `npm start`.
