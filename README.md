# API Gateway

Gateway trung tâm cho các API của Zenda. Gateway kiểm tra access token JWT của Keycloak, phân quyền theo role, thêm thông tin người dùng vào request và định tuyến đến service qua Eureka.

## Công nghệ và cổng

- Java 21, Spring Boot 3.5, Spring Cloud Gateway (WebFlux).
- Cổng HTTP: `1000`.
- Phụ thuộc Eureka (`8761`), Keycloak (`9999`) và Redis (`6379`).

## Định tuyến

| Path | Service |
|---|---|
| `/v1/auth/**`, `/v1/users/**`, `/v1/public/provinces/**`, `/v1/public/wards/**` | `user-service` |
| `/v1/shops/**` | `shop-service` |
| `/v1/categories/**`, `/v1/public/categories/**`, `/v1/products/**`, `/v1/public/products/**` | `catalog-service` |

Inventory và các API `/v1/internal/**` không được expose qua gateway; giao tiếp nội bộ hiện dùng Eureka/Feign.

## Xác thực

- Login và các API `/v1/public/**` được cho phép không cần access token; các API còn lại yêu cầu JWT hợp lệ. Logout yêu cầu xác thực.
- Role được đọc từ claim `resource_access.auth-user.roles`.
- Với request đã xác thực, gateway chuyển tiếp username, Keycloak user ID và role qua các header `X-User-Name`, `X-Keycloak-User-Id`, `X-User-Roles`.
- Access token đã logout được kiểm tra blacklist trong Redis.

## Chạy local

Khởi động các phụ thuộc Eureka, Keycloak và Redis trước, rồi chạy tại thư mục project:

```powershell
.\mvnw.cmd spring-boot:run
```

URL gateway: `http://localhost:1000`.

## Cấu hình

Các route, URL Eureka/Keycloak/Redis và chính sách security nằm trong `src/main/resources/application.yaml` và `src/main/java/.../config`. Khi đổi cổng hoặc địa chỉ service, cập nhật cấu hình tương ứng; không đưa secret vào README hoặc source control.
