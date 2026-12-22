# LuxeRetail Global Flash Sale — Dockerized Microservices on AWS (`LuxeRetail-G09-MP`)

Case Study 4 implementation using **Java 17 + Spring Boot 3.2**, **Spring Cloud Netflix Eureka (Discovery Server + 5 Discovery Client Microservices)**, **Docker Containers**, **Amazon ECR**, **Amazon Aurora PostgreSQL**, **Amazon EC2**, **Amazon SQS**, **Amazon S3 + CloudFront**, and **GitHub Actions DevSecOps**.

## Architecture Components

* **`eureka-server` (`:8761`)**: Spring Cloud Netflix Eureka Discovery Server (`@EnableEurekaServer`).
* **5 Eureka Discovery Client Microservices (Dockerized & Pushed to Amazon ECR):**
  1. **`inventory-service` (`:8081`)**: Flash-sale Sri Lankan rice stock (`RICE-KEERI-01`, `RICE-NADU-02`, `RICE-KEKULU-03`) backed by **Amazon Aurora PostgreSQL**.
  2. **`order-service` (`:8080`)**: Checkout orchestrator discovering all 4 services via Eureka + **Amazon SQS** async decoupling.
  3. **`payment-service` (`:8082`)**: Flash-sale payment authorization (`POST /api/payments/charge`).
  4. **`notification-service` (`:8083`)**: Customer order confirmation logs (`POST /api/notifications/send`).
  5. **`delivery-service` (`:8084`)**: Flash-sale dispatch scheduling (`POST /api/deliveries/schedule`).
* **`frontend-ui` (`:80`)**: Nginx reverse proxy + Sri Lankan Rice Flash Sale web UI accessible directly via the EC2 public IP (`http://<EC2_IP>/`).
* **`.github/workflows/devsecops.yml`**: Maven build & JUnit tests $\rightarrow$ SonarCloud Quality Gate $\rightarrow$ Trivy filesystem & Docker image security scans $\rightarrow$ push to **Amazon ECR** $\rightarrow$ automated **AWS SSM** deployment to EC2 + S3 sync.
* **`docker-compose.aws.yml`**: Production container stack pulling images from Amazon ECR and connecting to Aurora PostgreSQL & SQS.
