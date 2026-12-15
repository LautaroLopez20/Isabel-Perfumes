# AGENTS.md

Guía para agentes de IA que trabajen en este repositorio.
**Leer `SPEC.md` y `docs/constitution.md` antes de implementar y respetar su alcance.**

## Proyecto

Isabel Perfumes: catálogo digital de perfumes con panel de administración.
Sin carrito, pagos ni envíos. Conversión por WhatsApp/Instagram.

## Estructura

```
backend/            # Spring Boot + Maven (Java 21)
frontend/           # Angular: sitio público + admin lazy en /admin
docker-compose.yml  # PostgreSQL local
```

## Stack

- **Backend:** Spring Boot, Maven, Java 21, JPA/Hibernate, PostgreSQL, Flyway.
- **Frontend:** Angular, PrimeNG (admin), Tailwind + SCSS (público),
  Fraunces + Inter.
- **Imágenes:** Cloudinary.
- **Base de datos local:** PostgreSQL en Docker.

## Comandos

```bash
# Base de datos
docker compose up -d db

# Backend (http://localhost:8080)
cd backend
mvn spring-boot:run

# Frontend (http://localhost:4200, proxy /api -> 8080)
cd frontend
npm install
npm start

# Tests y build
cd backend && mvn test
cd frontend && npm test
cd frontend && npm run build
```

## Variables de entorno

| Variable                                | Uso                           |
| --------------------------------------- | ----------------------------- |
| `DB_URL`                              | URL JDBC de PostgreSQL        |
| `DB_USER` / `DB_PASSWORD`           | Credenciales de base de datos |
| `ADMIN_USERNAME` / `ADMIN_PASSWORD` | Administrador inicial         |
| `CLOUDINARY_URL`                      | Credenciales de Cloudinary    |

Nunca commitear credenciales reales. Usar `.env` (ignorado por git) o variables
del sistema.

## Convenciones de código

- Idiomas: **código e identificadores en inglés**, **textos de UI en español
  (es-AR)**.
- Dinero: `BigDecimal`, nunca `double`. Moneda fija ARS.
- Backend: DTOs para la API, nunca exponer entidades. Bean Validation en
  requests. Paquete base `com.isabelperfumes`.
- Migraciones: solo Flyway. No usar `ddl-auto=update`.
- API: `/api/public/**` (público), `/api/admin/**` (autenticado),
  `/api/auth/**` (login/logout/sesión).
- Frontend: componentes standalone, estructura `core/`, `shared/`,
  `features/public/`, `features/admin/`. PrimeNG solo en admin; estilos
  editoriales propios en el público.
- Fechas ISO-8601. Respuestas de error consistentes (status + mensaje).

## Memoria

- Archivo de memoria persistente para agentes MEMORY.md.
- Actualizar despues de cada tarea.
- Mantener corto aproximadamente 50 lineas.

## Invariantes del dominio (no romper)

1. Cada presentación (ml) es un registro independiente: una card por formato.
2. `stock = 0` ⇒ agotado: badge "Agotado" y **sin botón de contacto**.
3. Orden del catálogo: disponibles primero, agotados al final; dentro de cada
   grupo destacados → nuevos → recientes.
4. Oferta deriva de `precio_oferta` (no hay booleano `oferta`).
5. Badges en card: Oferta > Nuevo > Destacado. "Réplica" solo en la ficha.
6. Precio obligatorio en ARS, formato `$15.000`.
7. Filtro "disponible" desactivado por defecto.
8. Máximo 8 destacados en la home y 5 imágenes por perfume.
9. Import: preview obligatoria, upsert por `id` o
   `nombre + marca + presentacion_ml`, solo filas válidas, sin imágenes.
10. Un solo administrador, sesión hasta cerrarla, sin recuperación de
    contraseña.

## Fuera de alcance (no implementar sin pedido explícito)

Carrito, pagos, envíos, agrupación de presentaciones, despliegue/hosting/dominio,
SEO, analítica, recuperación de contraseña, importación de fotos por ZIP,
favoritos, reseñas, múltiples administradores.

## Testing

- Backend: tests unitarios del parser de import (CSV/JSON, errores, precios,
  booleanos), reglas de stock/orden y tests de integración de auth y CRUD.
- Frontend: tests de servicios y guards; verificación manual de las vistas.
- Antes de dar una tarea por terminada: `mvn test` y `npm run build` en verde.
