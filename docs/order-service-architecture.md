
# LuxeRetail – Order Service and Cloud Architecture

## 1. Architecture Overview

LuxeRetail Global Flash Sale Platform follows a microservice
architecture using Java Spring Boot REST APIs and AWS cloud
services. Each microservice handles a specific business
responsibility.

## 2. Order Service

The Order Service is responsible for managing the order
lifecycle and coordinating business operations between
microservices.

Main responsibilities:

- Create, retrieve, update and cancel orders.
- Validate order quantities and customer information.
- Coordinate inventory reservation and restocking.
- Communicate with payment, delivery and notification services.
- Provide recent order management.
- Report Eureka service discovery status.

## 3. REST API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| POST | /api/orders | Create an order |
| GET | /api/orders | Retrieve orders |
| PUT | /api/orders/{id} | Update an order |
| DELETE | /api/orders/{id} | Cancel an order |
| GET | /api/orders/discovery-status | Check service discovery |

## 4. Microservice Communication

The Order Service communicates with downstream services
using a load-balanced RestTemplate and logical Eureka
service names.

Connection timeout: 5 seconds.
Read timeout: 10 seconds.

These settings help prevent prolonged waiting when
downstream services are unavailable.

## 5. Eureka Service Discovery

Eureka provides dynamic service registration and discovery.
Microservices communicate using logical service names
instead of fixed IP addresses.

The enhanced discovery endpoint reports individual
service discovery status and overall discovery availability.

## 6. AWS Cloud Architecture

| Component | Purpose |
|---|---|
| Amazon EC2 | Host Dockerized microservices |
| Amazon ECR | Store Docker container images |
| Amazon Aurora PostgreSQL | Persistent relational data storage |
| Amazon SQS | Support asynchronous order messaging |
| Eureka Server | Service registration and discovery |
| Docker Compose | Container deployment and coordination |

## 7. Architecture Diagram

```mermaid
flowchart TD
    U[Customer] --> F[Frontend UI]

    subgraph AWS[AWS Cloud]
        ECR[Amazon ECR] --> EC2

        subgraph EC2[Amazon EC2 - Docker Containers]
            F --> O[Order Service - 8080]
            O --> I[Inventory Service - 8081]
            O --> P[Payment Service - 8082]
            O --> N[Notification Service - 8083]
            O --> D[Delivery Service - 8084]

            O -.-> E[Eureka Server - 8761]
            I -.-> E
            P -.-> E
            N -.-> E
            D -.-> E
        end

        O --> DB[(Amazon Aurora PostgreSQL)]
        O --> Q[Amazon SQS]
    end
```

## 8. Deployment Rationale

AWS EC2 supports container-based deployment while Amazon
ECR provides centralized container image storage.

Amazon Aurora PostgreSQL provides persistent database
storage. Amazon SQS supports asynchronous communication
and reduces direct dependencies between processing tasks.

Environment variables allow deployment settings to be
configured without hardcoding database credentials.

## 9. Validation

The Order Service Maven build completed successfully.

- Tests executed: 4
- Failures: 0
- Errors: 0
- Skipped: 0

Live integration testing is required to verify the complete
distributed architecture.

## 10. Individual Contribution

Contributor: Hiruni Tharushika

Assigned responsibility:
Java Microservice and Cloud Architecture.

Individual improvements include quantity validation,
REST API validation testing, Maven configuration,
a standalone Recent Orders interface, HTTP timeouts,
and enhanced Eureka discovery reporting.
