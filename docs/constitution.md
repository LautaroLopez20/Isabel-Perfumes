# Constitución de Isabel Perfumes

1. **Stack mínimo**: solo Angular, Spring Boot, PostgreSQL y Cloudinary; toda dependencia nueva se justifica y se aprueba antes de sumarse.
2. **Alcance explícito**: no construir carrito, pagos, envíos, deploy, SEO ni analítica sin pedido del usuario.
3. **Lógica en el backend**: reglas de negocio (stock, oferta, orden, import) viven en servicios del backend; el frontend solo presenta y valida formato.
4. **Tests obligatorios**: toda regla de negocio nueva tiene test, y `mvn test` + `npm run build` pasan antes de dar una tarea por terminada.
5. **Datos mínimos y protegidos**: sin datos personales de visitantes; credenciales solo por variables de entorno, contraseñas con BCrypt, `/api/admin/**` siempre autenticado.
6. **Un idioma por capa**: código, entidades y rutas en inglés; todo texto visible al usuario en español es-AR.
