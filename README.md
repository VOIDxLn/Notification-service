# 📬 notification-service

Microservicio de **VivaEventos** responsable de enviar notificaciones por correo electrónico cada vez que se efectúa un pago u otro evento relevante en la plataforma. Consume mensajes de RabbitMQ publicados por el `payment-service` y los procesa de forma asíncrona, registrando cada intento en base de datos para trazabilidad y reintentos automáticos.

---

## ¿Para qué sirve?

Cuando un usuario compra una boleta o confirma un pago, el `payment-service` publica un evento en RabbitMQ. Este microservicio:

1. Consume el evento de la cola.
2. Renderiza el correo con la plantilla Thymeleaf correspondiente.
3. Envía el correo vía Mailtrap SMTP.
4. Registra el resultado (SENT / PENDING / FAILED / DEAD) en PostgreSQL.
5. Reintenta automáticamente si el envío falla, usando backoff exponencial.

---

## 🛠 Tecnologías

| Tecnología | Versión | Uso |
|---|---|---|
| Java | 21 | Lenguaje principal |
| Spring Boot | 3.3.x | Framework base |
| Spring AMQP | — | Consumo de mensajes RabbitMQ |
| Spring Mail | — | Envío de correos SMTP |
| Thymeleaf | — | Renderizado de plantillas HTML |
| Resilience4j | — | Circuit breaker y reintentos |
| Flyway | — | Migraciones de base de datos |
| PostgreSQL | 16 | Persistencia de logs de notificación |
| RabbitMQ | 3.13 | Broker de mensajería |
| Mailtrap | — | Sandbox SMTP para pruebas de correo |
| Docker + Compose | — | Contenedorización y orquestación |
| Maven | 3.9.x | Gestión de dependencias y build |

---

## 📦 Dependencias externas

Este microservicio **requiere** que los siguientes servicios estén disponibles antes de arrancar:

- **PostgreSQL** — almacena el log de notificaciones.
- **RabbitMQ** — cola desde donde se consumen los eventos de pago.
- **Mailtrap** — servidor SMTP sandbox para envío de correos (reemplazable por cualquier proveedor SMTP en producción).
- **payment-service** — publica los eventos de pago en RabbitMQ. Este microservicio no se comunica directamente con él; solo consume sus mensajes.

---

## 🚀 Cómo levantar el microservicio

### Prerrequisitos

- [Docker Desktop](https://www.docker.com/products/docker-desktop/) instalado y corriendo.
- Cuenta en [Mailtrap](https://mailtrap.io) con un inbox creado.

### 1. Clonar el repositorio

```bash
git clone <url-del-repositorio>
cd notification-service
```

### 2. Crear el archivo `.env`

En la raíz del proyecto (junto al `docker-compose.yml`), crea un archivo `.env` con tus credenciales de Mailtrap:

```env
MAILTRAP_USERNAME=tu_username_de_mailtrap
MAILTRAP_PASSWORD=tu_password_de_mailtrap
```

> Las credenciales las encuentras en **Mailtrap → Email Testing → tu Inbox → Show Credentials → sección SMTP**.

### 3. Levantar los contenedores

```bash
# Primera vez (construye la imagen de la aplicación)
docker compose up --build

# Siguientes veces
docker compose up -d
```

Esto levanta automáticamente:
- `vivaeventos-postgres-notif` en el puerto `5433`
- `vivaeventos-rabbitmq` en los puertos `5672` (AMQP) y `15672` (UI de administración)
- `vivaeventos-notification` en el puerto `8083`

### 4. Verificar que todo está UP

```bash
docker compose logs -f notification-service
```

Cuando veas `Started NotificationServiceApplication`, el servicio está listo.

### 5. Detener los contenedores

```bash
# Detiene los contenedores pero conserva los datos (volúmenes)
docker compose down

# Detiene y elimina todos los datos
docker compose down --volumes
```

---

## 🧪 Pruebas con Thunder Client

### Instalación

En VS Code → Extensions → buscar **Thunder Client** → Install.

---

### Paso 1 — Verificar que el servicio está vivo

```
GET http://localhost:8083/actuator/health
```

Respuesta esperada:

```json
{
  "status": "UP",
  "components": {
    "db": { "status": "UP" },
    "rabbit": { "status": "UP" }
  }
}
```

---

### Paso 2 — Enviar notificación de pago confirmado

```
POST http://localhost:8083/api/notifications/send
Content-Type: application/json
```

```json
{
  "correlationId": "ord-001",
  "recipientEmail": "tu@email.com",
  "recipientName": "Juan Pérez",
  "notificationType": "PAYMENT_CONFIRMED",
  "templateVariables": {
    "eventName": "Festival Rock 2026",
    "amount": "150000",
    "currency": "COP"
  }
}
```

Respuesta esperada: `200 OK` — `"Evento procesado"`

Luego verifica en tu **inbox de Mailtrap** que el correo llegó correctamente.

---

### Paso 3 — Enviar notificación de boleta comprada

```
POST http://localhost:8083/api/notifications/send
Content-Type: application/json
```

```json
{
  "correlationId": "ord-002",
  "recipientEmail": "tu@email.com",
  "recipientName": "Juan Pérez",
  "notificationType": "TICKET_PURCHASED",
  "templateVariables": {
    "eventName": "Festival Rock 2026",
    "ticketCode": "QR-ABC-123"
  }
}
```

---

### Paso 4 — Consultar historial por correlationId

```
GET http://localhost:8083/api/notifications/correlation/ord-001
```

Respuesta esperada: lista de logs con el estado `SENT` y metadata del envío.

---

### Paso 5 — Reintento manual

Si una notificación quedó en estado `FAILED` o `DEAD`, puedes reintentarla con su `id` (UUID que retorna el endpoint anterior):

```
POST http://localhost:8083/api/notifications/{id}/retry
```

---

### Tipos de notificación disponibles

| `notificationType` | Descripción |
|---|---|
| `PAYMENT_CONFIRMED` | Pago confirmado exitosamente |
| `TICKET_PURCHASED` | Boleta comprada |
| `PAYMENT_FAILED` | Pago rechazado |
| `EVENT_REMINDER` | Recordatorio de evento próximo |
| `EVENT_CANCELLED` | Evento cancelado |
| `EVENT_UPDATED` | Evento con cambios |
| `REFUND_PROCESSED` | Devolución procesada |

---

### Ver logs en tiempo real durante las pruebas

```bash
docker compose logs -f notification-service
```

Salida esperada al enviar un correo exitoso:

```
[LISTENER] Mensaje recibido tipo=PAYMENT_CONFIRMED correlationId=ord-001
[EMAIL]    Enviando tipo=PAYMENT_CONFIRMED correlationId=ord-001 a=tu@email.com
[EMAIL]    Enviado exitosamente correlationId=ord-001
```

---

## 📁 Estructura del proyecto

```
src/
├── main/java/com/vivaeventos/notification/
│   ├── config/          # Configuración de RabbitMQ y Mail
│   ├── controller/      # Endpoints REST
│   ├── dto/             # DTOs y mapper
│   ├── entity/          # Entidades JPA (NotificationLog)
│   ├── exception/       # Excepciones personalizadas
│   ├── listener/        # Consumidor RabbitMQ y scheduler de reintentos
│   ├── repository/      # Repositorio JPA
│   ├── service/         # Interfaces e implementaciones
│   └── util/            # TemplateResolver y RetryDelayCalculator
└── main/resources/
    ├── db/migration/    # Scripts Flyway (SQL)
    ├── templates/email/ # Plantillas Thymeleaf (.html)
    └── application.yml
```

---

## 🔁 Flujo completo

```
payment-service
      │
      │  publica evento en RabbitMQ
      ▼
vivaeventos.notifications.email.queue
      │
      │  EmailNotificationListener consume el mensaje
      ▼
NotificationServiceImpl.processEvent()
      │
      ├── Persiste log en PostgreSQL (estado: PENDING)
      ├── Renderiza HTML con Thymeleaf
      ├── Envía correo vía Mailtrap SMTP
      │
      ├── Éxito  → actualiza estado a SENT  → ACK a RabbitMQ
      └── Fallo  → actualiza estado a PENDING con next_retry_at
                → NACK → mensaje va a la DLQ
                → NotificationRetryScheduler reintenta cada 60s
```