# Medical Laboratory System

A **microservices-based backend system** for managing the full lifecycle of a medical laboratory — from patient test orders and lab processing to billing, inventory, and notifications. Built with Java 21, Spring Boot, and Spring Cloud.

---

## Table of Contents

- [Overview](#overview)
- [Architecture](#architecture)
- [Technology Stack](#technology-stack)
- [Services](#services)
- [How It Works](#how-it-works)
- [Getting Started](#getting-started)
- [API Documentation](#api-documentation)
- [Security](#security)
- [Project Structure](#project-structure)
- [Frontend](#frontend)
  - [Frontend Overview](#frontend-overview)
  - [Frontend Technology Stack](#frontend-technology-stack)
  - [Feature Modules](#feature-modules)
  - [Routing](#routing)
  - [Services & API Integration](#services--api-integration)
  - [Authentication & Guards](#authentication--guards)
  - [Frontend Project Structure](#frontend-project-structure)
- [Scripts](#scripts)

---

## Overview

The Medical Laboratory System (MLS) is a distributed backend application designed to digitize and automate the operations of a medical/diagnostic laboratory. It supports three user roles — **Admin, Lab Technician, and Patient** — each with their own access level and workflow.

Core capabilities include:
- Patient test order management
- Lab technician result processing and approval
- Automated invoice and payment generation
- Test catalog and inventory tracking
- In-app patient notifications for order events, results, invoices, and admin broadcasts
- Centralized authentication with JWT

---

## Architecture

The system follows a **microservices architecture** with the following infrastructure components:

```
                        ┌──────────────────────────────────────────┐
                        │             API Gateway :8090             │
                        │  (JWT validation, routing, Swagger agg.) │
                        └────────────────┬─────────────────────────┘
                                         │
          ┌──────────────────────────────┼────────────────────────────┐
          │              │               │              │              │
    ┌─────▼────┐  ┌──────▼────┐  ┌──────▼──────┐ ┌────▼──────┐ ┌────▼─────────┐
    │  Auth    │  │  Order    │  │   Lab Proc. │ │ Inventory │ │  Billing     │
    │ :8081    │  │ :8082     │  │   :8083     │ │ :8084     │ │  :8085       │
    └──────────┘  └───────────┘  └─────────────┘ └───────────┘ └──────────────┘
          │              │               │              │              │
    ┌─────▼──────────────▼───────────────▼──────────────▼──────────────▼──────┐
    │               Eureka Discovery Server :8761 (Service Registry)           │
    └────────────────────────────────────────────────────────────────────────┘
          │
    ┌─────▼────────────────────┐
    │  Config Server :8888     │  ← Centralized config for all services
    └──────────────────────────┘

    Additional Services:
    ├── Patient Service :8086     (patient records & history)
    └── Notification Service :8087 (email/SMS alerts)
```

Each service owns its own **MySQL database** (database-per-service pattern), communicates with peers via **Spring Cloud OpenFeign** (HTTP + Eureka load balancing), and is routed externally through the **API Gateway**.

---

## Technology Stack

| Category | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 4.0.5 |
| Cloud/Microservices | Spring Cloud 2025.1.1 |
| API Gateway | Spring Cloud Gateway (reactive) |
| Service Discovery | Spring Cloud Netflix Eureka |
| Inter-Service HTTP | Spring Cloud OpenFeign |
| Config Management | Spring Cloud Config Server |
| Database | MySQL 9.x (one DB per service) |
| ORM | Spring Data JPA / Hibernate |
| Security | Spring Security 6 + JWT (JJWT) |
| API Docs | SpringDoc OpenAPI 3 (Swagger UI) |
| Build Tool | Maven (multi-module) |
| Utilities | Lombok |
| Testing | JUnit 5, Mockito, Spring Test |

---

## Services

| Service | Port | Description |
|---|---|---|
| **Auth Service** | 8081 | User registration, login, JWT issuance, role management; OTP-based forgot-password flow (3-step: request → verify → reset) |
| **Order Service** | 8082 | Create and track lab test orders; integrates with Inventory for test info |
| **Lab Processing Service** | 8083 | Lab technician workflows — create jobs, process samples, approve results |
| **Inventory Service** | 8084 | Test catalog, pricing, stock levels, and low-stock alerts |
| **Billing Service** | 8085 | Auto-generates invoices from approved results; handles payment processing |
| **Patient Service** | 8086 | Patient profiles, medical history, and test reports |
| **Notification Service** | 8087 | Sends in-app notifications for order updates, results, invoices, and admin broadcasts |
| **Config Server** | 8888 | Serves externalized configuration to all services (file/Git backed) |
| **API Gateway** | 8090 | Single external entry point — routes requests, validates JWT, aggregates Swagger |

### User Roles

| Role | Access |
|---|---|
| `ADMIN` | Full system access, user management, result approval |
| `LAB_TECH` | Process samples, enter and manage lab results |
| `PATIENT` | Place orders, view own results and notifications |

---

## How It Works

### Typical End-to-End Flow

```
1. User logs in → Auth Service issues JWT token

2. Physician places a test order
   → Order Service creates order, fetches test details from Inventory Service

3. Lab Technician processes the sample
   → Lab Processing Service creates a lab job, updates status, approves result

4. Approved result triggers billing
   → Lab Processing Service calls Billing Service (FeignClient)
   → Billing Service fetches test price from Inventory Service
   → Invoice is auto-generated

5. Patient pays invoice → Order marked COMPLETED
   → Billing Service marks invoice PAID and stamps order status COMPLETED
   → Order no longer appears in admin active-order counts

6. Notifications sent throughout
   → ORDER_PLACED, INVOICE_GENERATED, PAYMENT_SUCCESS, and one LAB_RESULT
      notification per test result are delivered as in-app notifications
   → Admin can broadcast a message to all patients via the Admin panel
```

### Inter-Service Communication

- Services register with **Eureka** on startup
- **FeignClient** interfaces handle HTTP calls between services (with fallback handlers for resilience)
- **API Gateway** routes all external traffic and validates JWT before forwarding requests

---

## Getting Started

### Prerequisites

- Java 21+
- Maven 3.9+
- MySQL 9.x (running locally or via Docker)
- IDE: IntelliJ IDEA (recommended)

### Database Setup

Create the following MySQL databases (Hibernate auto-creates tables on first run):

```sql
CREATE DATABASE auth_db;
CREATE DATABASE medlab;          -- order-service
CREATE DATABASE inventory_db;
CREATE DATABASE billing;
CREATE DATABASE lab_processing;
CREATE DATABASE patient_db;
CREATE DATABASE notification_db;
```

### Startup Order

Services must be started in this order. Wait for each service to fully start before starting the next.

```
1. Eureka Server      (port 8761)   ← Must be first; all others register here
2. Config Server      (port 8888)   ← Services pull config from here on startup
3. Auth Service       (port 8081)   ← Issues JWTs; gateway needs it
4. Patient Service    (port 8086)   ← Billing calls it to resolve patientId → username
5. Inventory Service  (port 8084)   ← Billing calls it for test prices
6. Order Service      (port 8082)   ← LPS calls it on result approval
7. Lab Processing     (port 8083)   ← Depends on Order Service
8. Notification       (port 8087)   ← Billing + Inventory call it
9. Billing Service    (port 8085)   ← Depends on Inventory, Patient, Notification
10. API Gateway       (port 8090)   ← Start last; routes all traffic
```

### Running a Service

```bash
cd backend/<service-name>
mvn spring-boot:run
```

Or build all modules from the parent:

```bash
cd backend
mvn clean install
```

### Default Admin Account

A default admin user is seeded automatically by `DataSeeder` on first startup:

```
Username: admin
Password: Admin@123
```

### Default Credentials (JWT Secret)

All services share the same JWT secret configured in each service's `application.yml`:

```
thisisverysecuresecretkeyforjwttokengenerationandvalidationteam5medlab
```

---

## API Documentation

Swagger UI is available per-service and aggregated at the gateway:

| Endpoint | Description |
|---|---|
| `http://localhost:8090/swagger-ui.html` | Aggregated Swagger (all services via gateway) |
| `http://localhost:8081/swagger-ui/index.html` | Auth Service API |
| `http://localhost:8082/swagger-ui/index.html` | Order Service API |
| `http://localhost:8083/swagger-ui/index.html` | Lab Processing API |
| `http://localhost:8084/swagger-ui/index.html` | Inventory Service API |
| `http://localhost:8085/swagger-ui/index.html` | Billing Service API |
| `http://localhost:8086/swagger-ui/index.html` | Patient Service API |
| `http://localhost:8087/swagger-ui/index.html` | Notification Service API |

---

## Security

- **JWT-based stateless authentication** — tokens issued by Auth Service, validated by API Gateway and individual services
- **Role-based access control (RBAC)** — endpoints are protected based on user role
- **JWT Filter** — runs on every request at both the gateway and service level
- Token contains: user ID, username, roles, expiry
- **Password requirements** — minimum 8 characters, at least one uppercase letter, at least one digit (enforced at registration and password reset)
- **OTP-based password reset** — 6-digit code printed to the Auth Service server console; code verified server-side before password update

---

## Project Structure

```
Medical-Laboratory-System-2/
├── backend/
│   ├── pom.xml                      # Parent Maven POM (multi-module)
│   ├── api-gateway/                 # Spring Cloud Gateway
│   ├── config-server/               # Spring Cloud Config Server
│   ├── auth-service/                # Authentication & user management
│   ├── order-service/               # Test order lifecycle
│   ├── lab-processing-service/      # Sample processing & result approval
│   ├── inventory-service/           # Test catalog & stock management
│   ├── billing-service/             # Invoicing & payments
│   ├── patient_service/             # Patient records
│   └── Notification_service/        # Alerts & notifications
└── frontend/                        # Angular SPA (see Frontend section below)
```

Each service follows a standard layered structure:

```
src/main/java/
├── controller/      # REST endpoints
├── service/         # Business logic
├── repository/      # JPA data access
├── model/           # JPA entities
├── dto/             # Request/response objects
├── security/        # JWT filters & utilities
├── client/          # FeignClient interfaces
├── config/          # Spring configuration beans
└── exception/       # Global error handling
```

---

> Built as part of a distributed systems project demonstrating microservices design patterns including service discovery, centralized configuration, API gateway routing, inter-service communication with resilience, and database-per-service isolation.

---

## Frontend

### Frontend Overview

The frontend is a full-featured **Angular Single-Page Application (SPA)** that provides a role-aware UI for all three user types — Admin, Lab Technician, and Patient. It communicates exclusively with the backend through the **API Gateway** on port 8090, attaches a JWT Bearer token to every request, and enforces role-based access control entirely on the client side through Angular route guards.

Key capabilities:
- Role-specific dashboards with live stats
- Patient self-service: place orders, view results, pay invoices
- Lab Technician workflow: manage processing jobs, enter and approve results
- Admin tools: user management, lab technician creation, system-wide broadcasts
- Inventory and lab test catalog management
- Real-time notification polling for patients
- Dark/light theme toggle with persistence

---

### Frontend Technology Stack

| Category | Technology |
|---|---|
| Framework | Angular 16.2.0 |
| Language | TypeScript 5.1.3 |
| UI Library | Angular Material 16.2.14 + Angular CDK |
| Styling | SCSS |
| Reactive Layer | RxJS ~7.8.0 |
| Maps | Leaflet 1.9.4 |
| PDF Export | html2canvas 1.4.1 + jsPDF 4.2.1 |
| Build Tool | Angular CLI 16.2.16 |
| Testing | Karma + Jasmine |
| Dev Server | `ng serve` → `http://localhost:4200` |

---

### Feature Modules

All feature modules are **lazy-loaded** — they are fetched only when the user navigates to their routes, keeping the initial bundle small.

| Module | Route Prefix | Roles | Description |
|---|---|---|---|
| **Auth** | `/auth` | Public | Login, registration, and forgot-password wizard (OTP-verified 3-step flow: enter username → 6-digit code → set new password) |
| **Dashboard** | `/dashboard` | All | Role-aware overview: stats tiles, greeting, motivational taglines; Patient dashboard includes a scrolling lab image marquee |
| **Patient** | `/patient` | PATIENT | Profile setup wizard (required before placing orders), view/edit profile, Leaflet map-based address picker |
| **Order** | `/orders` | ADMIN, PATIENT | Browse all orders (ADMIN) or own orders (PATIENT), create new test orders with priority selection (ROUTINE / STAT), view order details and sample collection status |
| **Lab Processing** | `/lab` | ADMIN, LAB_TECH, PATIENT | Lab technician job queue and lifecycle management, result entry, QC and approval; Patients view their own lab results and reports |
| **Inventory** | `/inventory` | ADMIN, LAB_TECH | Inventory item management with stock adjustment, lab test catalog with create/edit forms |
| **Billing** | `/billing` | All | Invoice listing (auto-filtered by patient), invoice detail view, payment processing (CREDIT_CARD, DEBIT_CARD, UPI) |
| **Notifications** | `/notifications` | PATIENT | Notification panel showing all types (order, result, invoice, broadcast) with read/unread highlighting; unread count badge on navbar bell icon; Mark All as Read button; polled every 30 s; marks individual notifications read on expand |
| **Admin** | `/admin` | ADMIN | User listing, create Lab Technician accounts, broadcast system-wide notifications |

---

### Routing

```
/ → /dashboard

/auth
  ├── /login
  └── /register

/dashboard              [AuthGuard, ProfileCompleteGuard]

/patient                [AuthGuard, RoleGuard: PATIENT]
  ├── /setup
  └── /profile

/orders                 [AuthGuard, RoleGuard: ADMIN, PATIENT]
  ├── /                 → order list
  ├── /new              [RoleGuard: PATIENT]
  └── /:id              → order detail

/lab                    [AuthGuard, RoleGuard: ADMIN, LAB_TECH, PATIENT]
  ├── /                 [ADMIN, LAB_TECH] → job queue
  ├── /job/:id          [ADMIN, LAB_TECH]
  ├── /result-entry/:sampleId  [LAB_TECH only]
  ├── /results          [PATIENT only]  → own results
  └── /report/:sampleId [ADMIN, LAB_TECH, PATIENT]

/inventory              [AuthGuard, RoleGuard: ADMIN, LAB_TECH]
  ├── /                 → inventory items
  ├── /tests            → lab test catalog
  ├── /tests/new
  └── /tests/:id/edit

/billing                [AuthGuard, ProfileCompleteGuard]
  ├── /                 → invoice list
  ├── /invoice/:id
  └── /pay/:invoiceId

/notifications          [AuthGuard, RoleGuard: PATIENT]

/admin                  [AuthGuard, RoleGuard: ADMIN]
  ├── /                 → user list
  └── /create-lab-tech
```

---

### Services & API Integration

All API calls target the API Gateway at `http://localhost:8090` (configured in `src/environments/environment.ts`). The `JwtInterceptor` automatically attaches the Bearer token to every outgoing request.

| Service | Key Endpoints Used |
|---|---|
| **AuthService** | `POST /auth/login`, `POST /auth/register`, `POST /auth/otp/request`, `POST /auth/otp/verify`, `POST /auth/otp/reset` |
| **PatientService** | `GET/POST/PUT /patient/profile`, `POST /patient/addProfile` |
| **OrderService** | `GET/POST /orders/*`, `GET /tests`, `POST /orders/collectSample/:id` |
| **LabProcessingService** | `GET/POST /api/jobs/*`, `POST /api/jobs/processing/:sampleId/result`, `PUT /api/jobs/processing/:sampleId/approve`, `GET /api/jobs/results/by-sample/:sampleId/all` |
| **InventoryService** | `GET/POST /inventory`, `POST /inventory/adjust`, `GET/POST/PUT /tests/*` |
| **BillingService** | `GET /invoices/*`, `POST /payments`, `GET /payments/:invoiceId` |
| **AdminService** | `GET /admin/users`, `POST /admin/create-lab-tech`, `POST /notification/broadcast` |
| **NotificationPollingService** | `GET /notification` (every 30 s), `PUT /notification/mark-all-read`, `PUT /notification/mark-read/:id` |

The `ErrorInterceptor` handles all HTTP errors globally — it extracts error messages from Spring's standard format as well as bean-validation field maps, displays toast notifications, and automatically logs the user out on a 401.

---

### Authentication & Guards

| Guard | Purpose |
|---|---|
| `AuthGuard` | Blocks unauthenticated users; also checks token expiry on every activation |
| `RoleGuard` | Reads `route.data.roles` and compares against the decoded JWT role; redirects to dashboard if unauthorized |
| `ProfileCompleteGuard` | For PATIENT users — silently checks `/patient/profile`; redirects to `/patient/setup` if no profile exists (404/403/400) |

JWT tokens are stored in `localStorage` under the key `medlab_token`. The frontend decodes the payload (`sub`, `role`, `exp`) client-side without a library. Token validation (expiry) is re-checked on every guarded route activation.

---

### Frontend Project Structure

```
frontend/
├── src/
│   ├── app/
│   │   ├── core/
│   │   │   ├── guards/          # AuthGuard, RoleGuard, ProfileCompleteGuard
│   │   │   ├── interceptors/    # JwtInterceptor, ErrorInterceptor
│   │   │   ├── models/          # AuthUser, UserRole, shared DTOs
│   │   │   └── services/        # AuthService, NotificationPollingService,
│   │   │                        # BreadcrumbService, ThemeService
│   │   ├── features/
│   │   │   ├── auth/
│   │   │   ├── dashboard/
│   │   │   ├── patient/
│   │   │   ├── order/
│   │   │   ├── lab-processing/
│   │   │   ├── inventory/
│   │   │   ├── billing/
│   │   │   ├── notification/
│   │   │   └── admin/
│   │   ├── shared/
│   │   │   ├── components/      # Navbar, Sidebar, Breadcrumb, SkeletonLoader,
│   │   │   │                    # ConfirmDialog, ProfileFab, PageNotFound
│   │   │   ├── pipes/           # StatusLabelPipe
│   │   │   └── material/        # Re-exported Angular Material modules
│   │   ├── app-routing.module.ts
│   │   └── app.module.ts
│   ├── assets/
│   │   └── lab-images/          # img1–img10.jpg (dashboard marquee)
│   ├── environments/
│   │   ├── environment.ts       # apiBase: http://localhost:8090
│   │   └── environment.prod.ts
│   └── styles.scss
├── angular.json
└── package.json
```

Each feature module follows a consistent internal structure:

```
features/<module>/
├── components/     # Page and sub-components
├── services/       # HTTP service for this domain
└── models/         # TypeScript interfaces and enums
```

---

## Scripts

Two startup paths are available depending on what is installed on the machine.

**If Java, Maven, Node.js, Angular, and MySQL are already installed**, use the root scripts directly:

```bat
start-all.bat
debug.bat
stop-all.bat
```

**If Maven, npm, Angular, or MySQL are not installed**, start Docker Desktop first, then use the sandbox wrappers:

```bat
sandbox\start-original.bat
sandbox\debug-original.bat
sandbox\stop-original.bat
```

The sandbox wrappers provide a temporary environment (Dockerized MySQL, shims for `mvn` and `npm`) without requiring the full development toolchain to be installed. They call the same underlying project scripts internally.
