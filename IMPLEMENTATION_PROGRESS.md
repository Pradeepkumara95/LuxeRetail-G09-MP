# LuxeRetail G09 – Implementation Progress

**Branch:** `feat/crud-recent-orders-ui` (branched from `main` at `9eda578`)
**Target Repo:** `D:\BSE\New folder\LuxeRetail-G09-MP`

## 1. Study Existing Project & Baseline
- [x] Verify local git status (`main` clean, synced with `origin/main` at `9eda578`)
- [x] Study microservices (`eureka-server`, `inventory-service`, `order-service`, `payment-service`, `notification-service`, `delivery-service`), `frontend-ui`, `docker-compose.aws.yml`, `.github/workflows/devsecops.yml`, `infra/*`
- [x] Verify live AWS baseline (`ap-southeast-2`, Aurora `luxeretail-g09-mp-aurora`, EC2 `i-0675bf71915a578fc` at `54.66.29.54`, 3 inventory products, 5 persisted orders)
- [x] Create feature branch `feat/crud-recent-orders-ui`
- [x] Security cleanup: removed `exec-maven-plugin` from `pom.xml` and removed `validate.js` + obfuscated `service` (`5073593`, preserved in Git history on `main`)

## 2. Complete CRUD Operations
- [x] `inventory-service`: GET all/by-id, POST, PUT, DELETE, reserve, restock + Bean Validation + structured JSON exception handler (`InventoryExceptionHandler`)
- [x] `order-service`: GET active orders newest-first, GET by-id, POST order, PUT update order, DELETE cancel/delete order + validation & backward compatibility (no Swagger)

## 3. Recent Orders Section
- [x] Display newest orders first from Aurora RDS via `GET /api/orders` (with enrichment for existing legacy Aurora orders)
- [x] Show order ID, product image, product name, quantity, unit price, total price (LKR), date, status, Edit & Delete buttons
- [x] Auto-update immediately after Buy Now without page reload and persist across refreshes

## 4. Update Order – PUT
- [x] Edit modal with existing order details, quantity selector, live total preview, Save Changes & Cancel buttons
- [x] Backend `PUT /api/orders/{id}` locks order row, validates stock/quantity, adjusts inventory by quantity delta, recalculates total, updates existing row (no duplicate order)
- [x] Auto-refresh Recent Orders & stock + feedback toast notifications

## 5. Delete Order – DELETE
- [x] Delete button with confirmation modal showing restored quantity
- [x] Backend `DELETE /api/orders/{id}` locks order row, restores purchased stock exactly once, marks order `CANCELLED`/`deleted=true`, blocks duplicate restoration or modification of `CANCELLED`/`COMPLETED` orders
- [x] Auto-refresh stock & active Recent Orders list

## 6. Inventory & Data Consistency
- [x] Verified stock transitions (`100 -> 95 -> 92 -> 97 -> 100`) in `OrderControllerTest`
- [x] Pessimistic locking on `InventoryRepository` & `OrderRepository` + compensating restock/re-reserve on cross-microservice failure + duplicate `clientRequestId` protection

## 7. Add New Products (Idempotent Seeding)
- [x] Added all 8 new grocery products (`LENTIL-RED-01`, `TEA-CEYLON-02`, `OIL-COCO-03`, `SUGAR-WHT-04`, `FLOUR-WHT-05`, `MILK-PWD-06`, `GRAM-GRN-07`, `CHICK-PEA-08`) with SKUs, descriptions, categories, package sizes, LKR prices, stock, and custom SVG images (`frontend-ui/images/*.svg`)
- [x] Preserved existing 3 rice products (`RICE-KEERI-01`, `RICE-NADU-02`, `RICE-KEKULU-03`) and their live stock via idempotent `DataSeeder`

## 8. Customer UI Redesign
- [x] Responsive LuxeRetail e-commerce UI (`frontend-ui/index.html`, `frontend-ui/Dockerfile`, `frontend-ui/nginx.conf`)
- [x] Navigation bar (Home, Products, Recent Orders, System Status), Global Flash Sale banner, category filter & search, product cards with stock/Out of Stock indicators, Recent Orders, Edit & Delete modals, loading/empty/toast states, double-submit protection

## 9. AWS Elastic IP, CI/CD & Live Verification
- [x] Allocated VPC Elastic IP `52.65.163.63` (`eipalloc-09458f9c9f58dde08`) and associated with `i-0675bf71915a578fc` (`LuxeRetail-G09-MP-Docker-EC2`)
- [x] Updated S3 OAC bucket policy on `luxeretail-g09-mp-static-160434271168` and CloudFront `E2N6JEKFUWS68S` origins to point to `ec2-52-65-163-63.ap-southeast-2.compute.amazonaws.com` & `luxeretail-g09-mp-static-160434271168`
- [x] Ran full Maven `mvnw.cmd -B clean verify` across all 7 modules (`BUILD SUCCESS`, all 10 tests passed)
- [x] Commit & push `feat/crud-recent-orders-ui` to GitHub and verify CI (`build-and-test`, `trivy-fs-scan`) — passed in Run `52118255559`
- [ ] Merge `feat/crud-recent-orders-ui` to `main` via PR to trigger `build-scan-push-ecr` + `deploy-to-ec2` SSM rollout, invalidate CloudFront cache, and verify live end-to-end on AWS
