# IPScan - Sistema Distribuido para la Auditoría y Análisis del Direccionamiento IP

IPScan es una plataforma de software diseñada para la obtención de información, análisis y diagnóstico de conjuntos masivos de direcciones IP y nombres de dominio. La arquitectura implementa procesamiento asíncrono y comunicación en tiempo real para garantizar un flujo de auditoría de red eficiente, estructurado y seguro.

El sistema se encuentra completamente dockerizado, estructurándose bajo un paradigma desacoplado basado en microservicios y mensajería orientada a colas distribuidas (RMQ).

---

### Componentes y Contenedores

1. **Contenedor Spring Boot (`springboot`)**:
   - RNúcleo del sistema (Backend Core).
   - Implementa los mecanismos de seguridad mediante Spring Security 6 y gestiona la capa de persistencia relacional.
   - Provee el servidor de WebSockets bidireccionales y actúa como nodo productor y consumidor en la cola distribuida.
   - Sirve la interfaz gráfica desacoplada construida mediante HTML, Bootstrap 5 y CSS.
2. **Contenedor Analizador Sandbox (`analizador`)**:
   - Entorno de ejecución aislado basado en Alpine Linux diseñado exclusivamente para la ejecución de herramientas de diagnóstico de red (Whois, Ping, Traceroute y Nmap).
   - Expone un servicio HTTP interno mediante Python (Flask), accesible únicamente por el contenedor core. Implementa funciones de validación estricta del formato de entrada para neutralizar ataques de inyección de comandos en el sistema operativo.
3. **Contenedor PostgreSQL (`postgres`)**:
   - Sistema de gestión de bases de datos relacionales encargado de almacenar de forma persistente los registros de usuarios, planes de suscripción y el histórico de auditorías. También guardam la configuración
4. **Contenedor RabbitMQ (`rabbitmq`)**:
   - Broker de mensajería asíncrona encargado de gestionar la cola distribuida (protocolo AMQP). Permite procesar y encolar las peticiones de escaneo masivo sin degradar el rendimiento del contenedor backend principal.

---

## Flujo de Datos y Funcionamiento

### Autenticación y Control de Acceso
- **Autenticación Desacoplada**: El cliente realiza solicitudes de autenticación y registro mediante formularios asíncronos en la página principal, comunicándose con el controlador REST de Spring Security, el cual responde en JSON
- **Autorización basada en Roles**: Los usuarios con el rol estándar acceden a la interfaz de diagnóstico (`dashboard.html`), la cual limita la visibilidad exclusivamente al historial de análisis propios. Los usuarios administradores disponen de credenciales elevadas para ingresar a la consola de administración (`admin.html`), facilitando la gestión de usuarios, planes y monitorización de logs globales.

---

## Tecnologías Utilizadas

- **Capa Backend**:
  - **Spring Boot 3** (Lógica de negocio y servicios).
  - **Spring Security 6** (Cifrado de credenciales mediante BCrypt, gestión de sesiones y filtros REST).
  - **Spring Data JPA & Hibernate** (Mapeo objeto-relacional y persistencia).
  - **Spring WebSockets** (Sincronización interactiva de eventos en tiempo real).
  - **Spring AMQP** (Interacción con el middleware de colas RabbitMQ).
- **Capa Frontend**:
  - **HTML y Bootstrap 5** (Diseño y maquetación de interfaces responsivas).
  - **CSS** (Estilizado mediante variables personalizadas, sombras, transiciones y un tema oscuro).
  - **JavaScript** (Consumo de APIs REST, manipulación del DOM y gestión del ciclo de vida de WebSockets).
  - **OpenLayers API** (Mapeo geográfico interactivo para la representación física de coordenadas).
  - **FontAwesome** (Librería tipográfica de iconos vectoriales para la interfaz).
- **Infraestructura**:
  - **Docker y Docker Compose** (Containerización y orquestación del entorno de ejecución).
  - **PostgreSQL 15** (Base de datos relacional persistente).
  - **RabbitMQ** (Middleware de mensajería asíncrona).
  - **Python 3.10-Alpine y Flask** (Entorno aislado para ejecución segura de comandos de red).

---

## Guía de Despliegue y Credenciales

### Despliegue de la Aplicación
Para iniciar el ecosistema de contenedores, es necesario contar con Docker instalado en el sistema. Hace falta ejecutar este comando:

```bash
docker-compose up -d --build
```

### Credenciales del Seeder de Base de Datos
El DataSeeder generará estos usuarios:

| Rol | Usuario | Contraseña | Plan de Suscripción Inicial |
| :--- | :--- | :--- | :--- |
| **Usuario Estándar** | `user` | `user123` | Plan Premium (Profesional) — 19.99 €/mes |
| **Administrador** | `admin` | `admin123` | Plan Enterprise (Corporativo) — 99.99 €/mes |

### Instrucciones de acceso
1. Acceder utilizando este enlace [http://localhost:8080](http://localhost:8080).
