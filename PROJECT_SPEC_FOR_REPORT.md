# ĐẶC TẢ KỸ THUẬT DỰ ÁN `medifresh-quarkus`

Tài liệu này được tổng hợp trực tiếp từ mã nguồn thực tế của dự án **MediFresh** (`com.haui:medifresh-quarkus:1.0.0-SNAPSHOT`) để phục vụ viết báo cáo phân tích thiết kế hệ thống và vẽ các biểu đồ UML / ERD.

---

## 1. Tổng quan công nghệ & Cấu trúc thư mục

### 1.1. Công nghệ & Phiên bản (`pom.xml`)
- **Ngôn ngữ:** Java `21` (`<maven.compiler.release>21</maven.compiler.release>`, `<parameters>true</parameters>`)
- **Framework:** Quarkus `3.35.3` (`io.quarkus.platform:quarkus-bom`)
- **Kiến trúc:** Phân tầng Controller / Resource (JAX-RS RESTEasy Reactive) → Service (`@ApplicationScoped`) → Repository (Panache Repository) → Entity (JPA / Hibernate ORM) + Qute SSR Templates
- **Cơ sở dữ liệu:** MySQL (Local & Aiven MySQL trên production)

| Dependency | GroupId : ArtifactId | Vai trò chính |
| :--- | :--- | :--- |
| Web & REST | `io.quarkus:quarkus-rest` | Xây dựng RESTful API & MVC endpoint (RESTEasy Reactive) |
| JSON | `io.quarkus:quarkus-rest-jackson` | Serialize/Deserialize JSON với Jackson (`ObjectMapper`) |
| Template Engine | `io.quarkus:quarkus-rest-qute` | Render giao diện HTML phía server (Server-Side Rendering) |
| ORM & Repository | `io.quarkus:quarkus-hibernate-orm-panache` | Ánh xạ JPA/Hibernate và `PanacheRepositoryBase` |
| Driver CSDL | `io.quarkus:quarkus-jdbc-mysql` | Kết nối JDBC tới MySQL |
| Validation | `io.quarkus:quarkus-hibernate-validator` | Ràng buộc dữ liệu Bean Validation (`@NotBlank`, `@Email`, `@Min`, `@Pattern`...) |
| Bảo mật | `io.quarkus:quarkus-security-jpa` | Xác thực Form Auth, phân quyền RBAC và băm mật khẩu `BcryptUtil` (MCF) |
| CDI / DI | `io.quarkus:quarkus-arc` | Dependency Injection (`@ApplicationScoped`, `@Inject`, `@Transactional`) |
| AI / LLM | `io.quarkiverse.langchain4j:quarkus-langchain4j-ai-gemini` | Tích hợp Google Gemini API qua `@RegisterAiService` & `@Tool` (BOM `3.35.3`) |
| Kiểm thử | `io.quarkus:quarkus-junit`, `io.rest-assured:rest-assured` | Unit Test & Integration Test (scope `test`) |

---

### 1.2. Cây thư mục chính (`src/main/java` & `src/main/resources`)

```text
medifresh-quarkus/
├── Dockerfile
├── .dockerignore
├── pom.xml
└── src/main/
    ├── java/com/haui/
    │   ├── ai/
    │   │   ├── PharmacistAiService.java        # AI Service tư vấn dược sĩ (@RegisterAiService + tools)
    │   │   ├── PharmacyTools.java              # @Tool tra cứu thuốc còn hạn & còn tồn kho cho AI
    │   │   └── ProductAutofillAiService.java   # AI Service gợi ý điền 6 trường dược phẩm JSON
    │   ├── controller/
    │   │   ├── AccountResource.java            # Đơn hàng của tôi, hủy đơn PENDING, hồ sơ & đổi mật khẩu
    │   │   ├── AdminCategoryResource.java      # CRUD danh mục dược phẩm (/admin/categories)
    │   │   ├── AdminOrderResource.java         # Quản lý đơn hàng, tạo đơn thủ công, đổi trạng thái (/admin/orders)
    │   │   ├── AdminProductAiResource.java     # API AI gợi ý điền thông tin thuốc (/admin/api/products/ai-autofill)
    │   │   ├── AdminProductResource.java       # CRUD sản phẩm (/admin/products)
    │   │   ├── AdminResource.java              # Dashboard & Báo cáo doanh thu (/admin, /admin/revenue)
    │   │   ├── AdminUserResource.java          # CRUD người dùng (/admin/users)
    │   │   ├── AiConsultationResource.java     # API chat Dược sĩ AI (/api/ai/consult)
    │   │   ├── CartResource.java               # Xem, thêm (HTML & AJAX), cập nhật, xóa giỏ hàng (/cart)
    │   │   ├── CheckoutResource.java           # Trang & xử lý đặt hàng (/checkout)
    │   │   ├── ClientProductResource.java      # Danh mục công khai & Chi tiết sản phẩm (/category, /product/{id})
    │   │   ├── HealthResource.java             # Endpoint giám sát /health (GET & HEAD)
    │   │   ├── IndexResource.java              # Trang chủ, đăng nhập, đăng ký (/, /login, /register)
    │   │   ├── LogoutResource.java             # Đăng xuất & xóa cookie (/logout)
    │   │   ├── SearchResource.java             # API gợi ý tìm kiếm autocomplete (/api/search/suggest)
    │   │   └── UploadResource.java             # Phục vụ ảnh upload động (/uploads/{folder}/{fileName})
    │   ├── dto/
    │   │   ├── search/SearchSuggestResponseDto.java
    │   │   └── user/UserDto.java
    │   ├── exception/
    │   │   └── ErrorExceptionMapper.java       # Xử lý tập trung 403, 404, 500 (HTML & JSON)
    │   ├── model/
    │   │   ├── Cart.java
    │   │   ├── CartProduct.java
    │   │   ├── CartProductId.java
    │   │   ├── Category.java
    │   │   ├── Order.java
    │   │   ├── OrderProduct.java
    │   │   ├── OrderProductId.java
    │   │   ├── Product.java
    │   │   ├── Role.java
    │   │   └── User.java
    │   ├── repository/
    │   │   ├── CartProductRepository.java
    │   │   ├── CartRepository.java
    │   │   ├── CategoryRepository.java
    │   │   ├── OrderProductRepository.java
    │   │   ├── OrderRepository.java
    │   │   ├── ProductRepository.java
    │   │   ├── RoleRepository.java
    │   │   └── UserRepository.java
    │   └── service/
    │       ├── CartService.java
    │       ├── CategoryService.java
    │       ├── OrderService.java
    │       ├── ProductService.java
    │       ├── UploadService.java
    │       └── UserService.java
    └── resources/
        ├── application.properties
        ├── META-INF/resources/
        │   ├── favicon.svg
        │   ├── admin/css/admin-shared.css
        │   ├── client/css/                     # ai-pharmacist.css, cart.css, categories.css, client-shared.css, index.css, login.css, register.css
        │   ├── client/js/                      # ai-pharmacist.js, cart-ajax.js, product-detail.js, search-suggest.js
        │   └── uploads/user/                   # Ảnh mẫu seed sẵn
        └── templates/
            ├── error.html
            ├── layout/                         # admin-base.html, client-base.html
            ├── admin/                          # admin.html, admin-orders.html, admin-products.html, admin-users*.html, category.html, order-detail.html, product-form.html, revenue.html
            └── client/                         # cart.html, category.html, checkout.html, index.html, login.html, order-success.html, orders.html, product-detail.html, profile.html, register.html
```

---

## 2. Cơ sở dữ liệu & Danh sách Entity (ERD & Từ điển dữ liệu)

### 2.1. Sơ đồ quan hệ thực thể (ERD)

```mermaid
erDiagram
    roles ||--o{ users : "has"
    users ||--o| carts : "owns"
    users ||--o{ orders : "places"
    categories ||--o{ products : "contains"
    carts ||--o{ cart_product : "has"
    products ||--o{ cart_product : "in"
    orders ||--o{ order_product : "has"
    products ||--o{ order_product : "in"
```

---

### 2.2. Từ điển dữ liệu chi tiết từng Entity

#### 1) `Role` — Bảng `roles`
| Thuộc tính Java | Cột SQL | Kiểu Java / SQL | Ràng buộc & Ghi chú |
| :--- | :--- | :--- | :--- |
| `id` | `id` | `Integer` / `INT` | `@Id`, `@GeneratedValue(IDENTITY)` |
| `name` | `name` | `String` / `VARCHAR(20)` | `@Column(name = "`name`", length = 20, nullable = false)` |
| `description` | `description` | `String` / `TEXT` | `columnDefinition = "TEXT"` |
| `users` | *(inverse)* | `List<User>` | `@OneToMany(mappedBy = "role")` |

#### 2) `User` — Bảng `users` (`@UserDefinition`)
| Thuộc tính Java | Cột SQL | Kiểu Java / SQL | Ràng buộc & Ghi chú |
| :--- | :--- | :--- | :--- |
| `id` | `id` | `Integer` / `INT` | `@Id`, `@GeneratedValue(IDENTITY)` |
| `username` | `username` | `String` / `VARCHAR(100)` | `@Username`, `length = 100, unique = true`, `@NotBlank` |
| `email` | `email` | `String` / `VARCHAR(100)` | `length = 100, unique = true, nullable = false`, `@Email`, `@NotBlank` |
| `password` | `password` | `String` / `VARCHAR(255)` | `@Password(PasswordType.MCF)`, `length = 255`, `@NotBlank`, `@Size(min = 6)` |
| `fullName` | `full_name` | `String` / `VARCHAR(100)` | `length = 100, nullable = false`, `@NotBlank` |
| `address` | `address` | `String` / `VARCHAR(255)` | `length = 255` |
| `phone` | `phone` | `String` / `VARCHAR(15)` | `length = 15, unique = true`, `@Pattern("^$\|^[0-9]{10,15}$")` |
| `avatar` | `avatar` | `String` / `VARCHAR(1000)` | `length = 1000` |
| `role` | `role_id` | `Role` / `INT` (FK) | `@ManyToOne`, `@JoinColumn(name = "role_id")`; `@Roles` qua `getRoleName()` (mặc định `"USER"` nếu null) |
| `createdDate` | `created_date` | `LocalDateTime` / `DATETIME(6)` | Gán `LocalDateTime.now()` trong `@PrePersist` nếu null |
| `cart` | *(inverse)* | `Cart` | `@OneToOne(mappedBy = "user")` |

#### 3) `Category` — Bảng `categories`
| Thuộc tính Java | Cột SQL | Kiểu Java / SQL | Ràng buộc & Ghi chú |
| :--- | :--- | :--- | :--- |
| `id` | `id` | `Integer` / `INT` | `@Id`, `@GeneratedValue(IDENTITY)` |
| `name` | `name` | `String` / `VARCHAR(150)` | `nullable = false, length = 150`, `@NotBlank` |
| `slug` | `slug` | `String` / `VARCHAR(100)` | `length = 100` (tự sinh từ `name` nếu trống trong `@PrePersist`) |
| `description` | `description` | `String` / `VARCHAR(500)` | `length = 500` |
| `icon` | `icon` | `String` / `VARCHAR(50)` | `length = 50` (mặc định `"bi-grid"` trong `@PrePersist`) |
| `isActive` | `is_active` | `Boolean` / `BIT(1)` | Mặc định `true` |
| `displayOrder` | `display_order` | `Integer` / `INT` | Mặc định `0` |
| `createdDate` | `created_date` | `LocalDateTime` / `DATETIME(6)` | Gán `LocalDateTime.now()` trong `@PrePersist` nếu null |
| `productCount` | *(không lưu DB)* | `long` | `@Transient` — dùng để đổ số lượng sản phẩm khi hiển thị |

#### 4) `Product` — Bảng `products`
| Thuộc tính Java | Cột SQL | Kiểu Java / SQL | Ràng buộc & Ghi chú |
| :--- | :--- | :--- | :--- |
| `id` | `id` | `Integer` / `INT` | `@Id`, `@GeneratedValue(IDENTITY)` |
| `name` | `name` | `String` / `VARCHAR(150)` | `length = 150, nullable = false`, `@NotBlank` |
| `price` | `price` | `Double` / `DOUBLE` | `nullable = false`, `@NotNull`, `@Min(0)` |
| `detailDesc` | `detail_desc` | `String` / `TEXT` | `columnDefinition = "TEXT"` |
| `shortDesc` | `short_desc` | `String` / `VARCHAR(600)` | `length = 600` |
| `quantity` | `quantity` | `Integer` / `INT` | `nullable = false`, `@NotNull`, `@Min(0)` (Tồn kho hiện tại) |
| `sold` | `sold` | `Integer` / `INT` | `@Min(0)` (mặc định `0`) |
| `image` | `image` | `String` / `VARCHAR(1000)` | `length = 1000` |
| `isNew` | `is_new` | `Boolean` / `BIT(1)` | Mặc định `false` |
| `isHot` | `is_hot` | `Boolean` / `BIT(1)` | Mặc định `false` |
| `isActive` | `is_active` | `Boolean` / `BIT(1)` | Mặc định `true` |
| `createdDate` | `created_date` | `LocalDateTime` / `DATETIME(6)` | Gán `LocalDateTime.now()` trong `@PrePersist` |
| `expireDate` | `expire_date` | `Date` / `DATETIME` | Hạn sử dụng |
| `originCountry` | `origin_country` | `String` / `VARCHAR(100)` | `length = 100` (hiển thị mặc định `"Việt Nam"`) |
| `originalPrice` | `original_price` | `Long` / `BIGINT` | Giá gốc trước giảm (nullable) |
| `discountPercent` | `discount_percent` | `Integer` / `INT` | Phần trăm giảm giá `0..99` (nullable) |
| `packagingSpec` | `packaging_spec` | `String` / `VARCHAR(120)` | `length = 120` (hiển thị mặc định `"Hộp"`) |
| `dosageForm` | `dosage_form` | `String` / `TEXT` | `columnDefinition = "TEXT"` (Dạng bào chế) |
| `registrationNumber` | `registration_number` | `String` / `TEXT` | `columnDefinition = "TEXT"` (Số đăng ký lưu hành) |
| `usesAndEffects` | `uses_and_effects` | `String` / `TEXT` | `columnDefinition = "TEXT"` (Công dụng & Tác dụng) |
| `dosageAndUsage` | `dosage_and_usage` | `String` / `TEXT` | `columnDefinition = "TEXT"` (Cách dùng & Liều lượng) |
| `precautions` | `precautions` | `String` / `TEXT` | `columnDefinition = "TEXT"` (Lưu ý & Chống chỉ định) |
| `storageAndExpiry` | `storage_and_expiry` | `String` / `TEXT` | `columnDefinition = "TEXT"` (Bảo quản & Hạn dùng) |
| `category` | `category_id` | `Category` / `INT` (FK) | `@ManyToOne`, `@JoinColumn(name = "category_id")` |
| `cartProduct` | *(inverse)* | `List<CartProduct>` | `@OneToMany(mappedBy = "product")` |

#### 5) `Cart` — Bảng `carts`
| Thuộc tính Java | Cột SQL | Kiểu Java / SQL | Ràng buộc & Ghi chú |
| :--- | :--- | :--- | :--- |
| `id` | `id` | `Integer` / `INT` | `@Id`, `@GeneratedValue(IDENTITY)` |
| `user` | `user_id` | `User` / `INT` (FK) | `@OneToOne`, `@JoinColumn(name = "user_id", nullable = false, unique = true)` |
| `sum` | `sum` | `Integer` / `INT` | `@Column(name = "`sum`")`, mặc định `0` (số đầu mục sản phẩm trong giỏ) |
| `cartProducts` | *(inverse)* | `List<CartProduct>` | `@OneToMany(mappedBy = "cart", cascade = ALL, orphanRemoval = true)` |

#### 6) `CartProduct` — Bảng `cart_product` (Khóa ghép `CartProductId`)
- `CartProductId` (`@Embeddable`): `cartId` (`cart_id`, `Integer`), `productId` (`product_id`, `Integer`).

| Thuộc tính Java | Cột SQL | Kiểu Java / SQL | Ràng buộc & Ghi chú |
| :--- | :--- | :--- | :--- |
| `id` | *(composite PK)* | `CartProductId` | `@EmbeddedId` (`cart_id`, `product_id`) |
| `cart` | `cart_id` | `Cart` / `INT` (PK, FK) | `@ManyToOne(LAZY)`, `@MapsId("cartId")`, `@JoinColumn(name = "cart_id")` |
| `product` | `product_id` | `Product` / `INT` (PK, FK) | `@ManyToOne(LAZY)`, `@MapsId("productId")`, `@JoinColumn(name = "product_id")` |
| `quantity` | `quantity` | `Integer` / `INT` | `nullable = false` |
| `price` | `price` | `Double` / `DOUBLE` | Giá tại thời điểm thêm vào giỏ |

#### 7) `Order` — Bảng `orders`
| Thuộc tính Java | Cột SQL | Kiểu Java / SQL | Ràng buộc & Ghi chú |
| :--- | :--- | :--- | :--- |
| `id` | `id` | `Long` / `INT`/`BIGINT` | `@Id`, `@GeneratedValue(IDENTITY)` |
| `userId` | `user_id` | `Integer` / `INT` | `@Column(name = "user_id")` |
| `totalPrice` | `total_price` | `Double` / `DOUBLE` | Tổng tiền đơn hàng (đơn online gồm `SHIPPING_FEE = 29,000`) |
| `totalProduct` | `total_product` | `Integer` / `INT` | Tổng số lượng sản phẩm |
| `status` | `status` | `String` / `VARCHAR(255)` | Mặc định `"PENDING"` trong `@PrePersist` |
| `createdDate` | `created_date` | `LocalDateTime` / `DATETIME(6)` | Gán `LocalDateTime.now()` trong `@PrePersist` |
| `updatedDate` | `updated_date` | `LocalDateTime` / `DATETIME(6)` | Cập nhật trong `@PrePersist` & `@PreUpdate` |
| `updatedAt` | `updated_at` | `LocalDateTime` / `DATETIME(6)` | Cập nhật đồng bộ cùng `updatedDate` |
| `cancelReason` | `cancel_reason` | `String` / `VARCHAR(500)` | `length = 500` (Lý do hủy đơn) |
| `customerPhone` | `customer_phone` | `String` / `VARCHAR(30)` | `length = 30` (SĐT nhận hàng) |
| `shippingAddress` | `shipping_address` | `String` / `VARCHAR(500)` | `length = 500` (Địa chỉ giao hàng) |
| `paymentMethod` | `payment_method` | `String` / `VARCHAR(30)` | `length = 30` (`COD`, `BANK_TRANSFER`, `QR`) |
| `note` | `note` | `String` / `VARCHAR(500)` | `length = 500` (Ghi chú đơn hàng) |
| `orderProducts` | *(inverse)* | `List<OrderProduct>` | `@OneToMany(mappedBy = "order", cascade = ALL, fetch = LAZY)` |
| `user` | `user_id` (read-only) | `User` | `@ManyToOne(LAZY)`, `@JoinColumn(name = "user_id", insertable = false, updatable = false)` |

#### 8) `OrderProduct` — Bảng `order_product` (Khóa ghép `OrderProductId`)
- `OrderProductId` (`@Embeddable`): `orderId` (`Long`), `productId` (`Integer`).

| Thuộc tính Java | Cột SQL | Kiểu Java / SQL | Ràng buộc & Ghi chú |
| :--- | :--- | :--- | :--- |
| `id` | *(composite PK)* | `OrderProductId` | `@EmbeddedId` (`order_id`, `product_id`) |
| `order` | `order_id` | `Order` / `BIGINT` (PK, FK) | `@ManyToOne`, `@MapsId("orderId")`, `@JoinColumn(name = "order_id")` |
| `product` | `product_id` | `Product` / `INT` (PK, FK) | `@ManyToOne`, `@MapsId("productId")`, `@JoinColumn(name = "product_id")` |
| `quantity` | `quantity` | `Integer` / `INT` | Số lượng mua |
| `price` | `price` | `Double` / `DOUBLE` | Snapshot đơn giá tại thời điểm mua (`p.price`) |

---

### 2.3. Các giá trị Enum & Hằng số nghiệp vụ
- **Enum `OrderService.StatusUpdateOutcome`:**
  - `UPDATED`, `INVALID_DATA`, `NOT_FOUND`, `FINALIZED`, `INVALID_TRANSITION`, `MISSING_CANCEL_REASON`
- **Trạng thái đơn hàng (`Order.status`):**
  - `PENDING` (Chờ xử lý)
  - `PROCESSING` (Đang xử lý)
  - `COMPLETED` (Hoàn thành)
  - `CANCELLED` (Đã hủy)
- **Vai trò người dùng (`Role.name`):**
  - `ADMIN`, `USER`
- **Phương thức thanh toán (`Order.paymentMethod` / Checkout):**
  - `COD` (Thanh toán khi nhận hàng / Tiền mặt), `QR` (Chuyển khoản qua mã VietQR ở trang Checkout), `BANK_TRANSFER` (Chuyển khoản ở form tạo đơn Admin)

---

## 3. Danh sách toàn bộ Endpoint & Phân quyền (RBAC Matrix)

> **Cơ chế phân quyền tổng quát:** Trong `application.properties`, toàn bộ đường dẫn `/admin/*` được bảo vệ bởi `admin-policy` (`roles-allowed=ADMIN`). Ngoài ra các Resource Admin đều gắn `@RolesAllowed("ADMIN")`. Các đường dẫn khách hàng yêu cầu đăng nhập kiểm tra `SecurityIdentity` / `userService.getCurrentUser(identity)` để chuyển hướng về `/login` (HTML) hoặc trả HTTP `401` (JSON).

| URL | Method | Quyền truy cập | Controller | Mô tả chức năng |
| :--- | :--- | :--- | :--- | :--- |
| `/` | `GET` | Công khai (Public) | `IndexResource` | Trang chủ: danh mục active, sản phẩm còn hạn & active |
| `/login` | `GET` | Công khai (Public) | `IndexResource` | Trang đăng nhập |
| `/register` | `GET` | Công khai (Public) | `IndexResource` | Trang đăng ký tài khoản |
| `/register/create` | `POST` | Công khai (Public) | `IndexResource` | Xử lý đăng ký tài khoản mới (`USER`) |
| `/logout` | `POST` | Công khai / Đã login | `LogoutResource` | Xóa cookie `quarkus-credential`, chuyển về `/login` |
| `/category`, `/categories` | `GET` | Công khai (Public) | `ClientProductResource` | Khám phá & lọc sản phẩm theo danh mục / từ khóa |
| `/product/{id}` | `GET` | Công khai (Public) | `ClientProductResource` | Chi tiết sản phẩm (khóa mua nếu hết hạn / ngừng bán) |
| `/api/search/suggest` | `GET` | Công khai (Public) | `SearchResource` | Gợi ý tìm kiếm JSON (từ khóa, danh mục, tối đa 2 sản phẩm) |
| `/api/ai/consult` | `POST` | Công khai (Public) | `AiConsultationResource` | Chat tư vấn Dược sĩ AI (Gemini + tra cứu kho thật) |
| `/uploads/{folder}/{fileName}` | `GET` | Công khai (Public) | `UploadResource` | Phục vụ file ảnh upload hoặc ảnh seed sẵn |
| `/health` | `GET`, `HEAD` | `@PermitAll` | `HealthResource` | Endpoint kiểm tra sức khỏe cho UptimeRobot (`{"status":"UP"}`) |
| `/cart` | `GET` | Đã đăng nhập | `CartResource` | Xem giỏ hàng cá nhân |
| `/cart/api/add` | `POST` | Đã đăng nhập (`401` nếu chưa) | `CartResource` | Thêm sản phẩm vào giỏ bằng AJAX (kiểm tra hạn dùng/active) |
| `/cart/add` | `POST` | Đã đăng nhập | `CartResource` | Thêm sản phẩm vào giỏ (form thường) |
| `/cart/update` | `POST` | Đã đăng nhập | `CartResource` | Cập nhật số lượng sản phẩm trong giỏ |
| `/cart/cancel` | `POST` | Đã đăng nhập | `CartResource` | Xóa 1 sản phẩm khỏi giỏ |
| `/cart/clear` | `POST` | Đã đăng nhập | `CartResource` | Làm trống toàn bộ giỏ hàng |
| `/cart/checkout` | `GET` | Đã đăng nhập | `CartResource` | Chuyển hướng sang `/checkout` |
| `/checkout` | `GET` | Đã đăng nhập | `CheckoutResource` | Trang xác nhận thanh toán & địa chỉ giao hàng |
| `/checkout` | `POST` | Đã đăng nhập | `CheckoutResource` | Đặt hàng từ giỏ hàng, trừ kho nguyên tử, hiển thị VietQR nếu chọn `QR` |
| `/orders` | `GET` | Đã đăng nhập | `AccountResource` | Lịch sử đơn hàng của người dùng hiện tại |
| `/orders/{id}/cancel` | `POST` | Đã đăng nhập (Chủ đơn) | `AccountResource` | Khách tự hủy đơn khi trạng thái còn `PENDING` + hoàn kho |
| `/profile` | `GET` | Đã đăng nhập | `AccountResource` | Trang thông tin cá nhân & đổi mật khẩu |
| `/profile/update` | `POST` | Đã đăng nhập | `AccountResource` | Cập nhật họ tên, SĐT, địa chỉ |
| `/profile/password` | `POST` | Đã đăng nhập | `AccountResource` | Đổi mật khẩu (xác minh BCrypt hiện tại) |
| `/admin` | `GET` | `@RolesAllowed("ADMIN")` | `AdminResource` | Tổng quan Dashboard (doanh thu `COMPLETED`, đơn chờ, cảnh báo tồn/hạn) |
| `/admin/revenue` | `GET` | `@RolesAllowed("ADMIN")` | `AdminResource` | Thống kê doanh thu theo ngày/khoảng thời gian & biểu đồ Chart.js |
| `/admin/category` | `GET` | `@RolesAllowed("ADMIN")` | `AdminResource` | Redirect `303` sang `/admin/categories` |
| `/admin/categories` | `GET` | `@RolesAllowed("ADMIN")` | `AdminCategoryResource` | Danh sách danh mục kèm số lượng sản phẩm & tìm kiếm |
| `/admin/categories/save` | `POST` | `@RolesAllowed("ADMIN")` | `AdminCategoryResource` | Thêm mới / cập nhật danh mục (kiểm tra trùng tên & slug) |
| `/admin/categories/delete/{id}` | `GET` | `@RolesAllowed("ADMIN")` | `AdminCategoryResource` | Xóa danh mục (chặn nếu `productCount > 0`) |
| `/admin/categories/{id}/delete` | `POST` | `@RolesAllowed("ADMIN")` | `AdminCategoryResource` | Xóa danh mục (hỗ trợ cả form & JSON) |
| `/admin/products` | `GET` | `@RolesAllowed("ADMIN")` | `AdminProductResource` | Danh sách toàn bộ sản phẩm (gồm cả hết hạn/ngừng bán) & lọc |
| `/admin/products/save` | `POST` | `@RolesAllowed("ADMIN")` | `AdminProductResource` | Lưu/cập nhật sản phẩm (multipart upload ảnh & thông tin dược phẩm) |
| `/admin/products/edit/{id}` | `GET` | `@RolesAllowed("ADMIN")` | `AdminProductResource` | Trang sửa chi tiết sản phẩm |
| `/admin/products/delete/{id}` | `GET` | `@RolesAllowed("ADMIN")` | `AdminProductResource` | Xóa cứng nếu chưa có đơn hàng; hoặc chuyển `NGỪNG KINH DOANH` (`quantity=0, isActive=false`) |
| `/admin/api/products/ai-autofill` | `POST` | `@RolesAllowed("ADMIN")` | `AdminProductAiResource` | Gọi Gemini AI gợi ý điền 6 trường chi tiết dược phẩm |
| `/admin/orders` | `GET` | `@RolesAllowed("ADMIN")` | `AdminOrderResource` | Danh sách đơn hàng phân trang, lọc trạng thái, tìm kiếm |
| `/admin/orders/{id}` | `GET` | `@RolesAllowed("ADMIN")` | `AdminOrderResource` | Chi tiết đơn hàng |
| `/admin/orders/create` | `POST` | `@RolesAllowed("ADMIN")` | `AdminOrderResource` | Tạo đơn hàng thủ công từ Admin (trừ kho nguyên tử) |
| `/admin/orders/{id}/status` | `POST` | `@RolesAllowed("ADMIN")` | `AdminOrderResource` | Cập nhật trạng thái đơn hàng theo State Machine |
| `/admin/orders/update-status` | `POST` | `@RolesAllowed("ADMIN")` | `AdminOrderResource` | Endpoint form phụ cập nhật trạng thái đơn hàng |
| `/admin/orders/{id}/delete` | `POST` | `@RolesAllowed("ADMIN")` | `AdminOrderResource` | Hủy đơn hàng kèm `cancelReason` & hoàn tồn kho |
| `/admin/orders/delete/{id}` | `GET` | `@RolesAllowed("ADMIN")` | `AdminOrderResource` | Hủy đơn hàng nhanh (mặc định lý do `"Hủy bởi quản trị viên"`) |
| `/admin/users` | `GET` | `@RolesAllowed("ADMIN")` | `AdminUserResource` | Danh sách tài khoản người dùng |
| `/admin/users/add` | `GET` | `@RolesAllowed("ADMIN")` | `AdminUserResource` | Form thêm người dùng mới |
| `/admin/users/create` | `POST` | `@RolesAllowed("ADMIN")` | `AdminUserResource` | Tạo người dùng mới (băm BCrypt, upload avatar) |
| `/admin/users/edit/{id}` | `GET` | `@RolesAllowed("ADMIN")` | `AdminUserResource` | Form sửa người dùng |
| `/admin/users/edit` | `POST` | `@RolesAllowed("ADMIN")` | `AdminUserResource` | Cập nhật thông tin, vai trò & avatar người dùng |
| `/admin/users/view/{id}` | `GET` | `@RolesAllowed("ADMIN")` | `AdminUserResource` | Xem chi tiết thông tin người dùng |
| `/admin/users/delete/{id}` | `POST` | `@RolesAllowed("ADMIN")` | `AdminUserResource` | Xóa người dùng theo ID |

---

## 4. Chi tiết luồng nghiệp vụ cốt lõi

### 4.1. Luồng Đặt hàng (`OrderService.placeOrder` & `CheckoutResource.processCheckout`)
1. **Nhận yêu cầu (`POST /checkout`):** `CheckoutResource` xác thực `SecurityIdentity`; lấy `User` hiện tại và `Cart` qua `CartService.getCartByUserId(user.id)`. Nếu giỏ trống, chuyển hướng `/cart`.
2. **Giao dịch (`@Transactional OrderService.placeOrder`):**
   - Cập nhật `address` và `phone` mới nhất (nếu có nhập) lên `User` được quản lý.
   - Lọc các `CartProduct` hợp lệ (`quantity > 0`) và **sắp xếp tăng dần theo `product.id`** để đảm bảo thứ tự khóa dòng nhất quán khi nhiều người cùng mua nhiều mặt hàng trùng nhau (tránh deadlock).
   - Khởi tạo và `persist` bản ghi `Order` với `status = "PENDING"`, `totalPrice = 0.0`, `totalProduct = 0`.
   - Duyệt từng sản phẩm theo thứ tự đã sắp xếp:
     - Truy vấn lại `Product` từ DB; nếu `!p.isActiveFlag()` hoặc `p.isExpired()` (`expireDate != null && !expireDate.isAfter(LocalDate.now())`) → ném `ExpiredProductException` để **rollback toàn bộ transaction**.
     - **Cơ chế chống âm kho (Race Condition):** Gọi **Atomic Update** `ProductRepository.decrementStockAtomically(p.id, cp.quantity)` thực thi JPQL:
       `UPDATE Product p SET p.quantity = p.quantity - :qty WHERE p.id = :id AND p.quantity >= :qty`
     - Nếu `updatedRows == 0` → ném `InsufficientStockException("Sản phẩm " + p.name + " không đủ số lượng tồn kho")` để **JTA rollback toàn bộ đơn hàng và các lần trừ kho trước đó**.
     - Lưu `OrderProduct` kèm **snapshot đơn giá tại thời điểm mua (`p.price`)**, cộng dồn `subtotal` và `totalProduct`.
   - Gán `order.totalPrice = subtotal + SHIPPING_FEE` (`SHIPPING_FEE = 29,000.0`). *(Lưu ý: luồng tạo đơn thủ công `createManualOrder` của Admin tính `order.totalPrice = subtotal`, không cộng `SHIPPING_FEE`.)*
   - Xóa sạch `CartProduct` theo `cart.id` và đặt `cart.sum = 0`.
3. **Tạo mã VietQR (`client/order-success.html`):**
   - Nếu khách chọn `paymentMethod = "QR"`, giao diện hiển thị ảnh QR động qua dịch vụ VietQR:
     `https://img.vietqr.io/image/mb-6999908069999-compact2.png?amount={finalAmount}&addInfo=Thanh toan don hang {order.id}&accountName=BUI HUY THAI`
4. **Xử lý lỗi tại Controller:** `CheckoutResource` bắt `InsufficientStockException | ExpiredProductException` ngoài ranh giới `@Transactional` để render lại trang `/checkout` kèm thông báo lỗi cụ thể mà không làm mất giỏ hàng.

---

### 4.2. Vòng đời trạng thái Đơn hàng (State Machine)

```mermaid
stateDiagram-v2
    [*] --> PENDING : Đặt hàng / Tạo đơn mới
    PENDING --> PROCESSING : Admin duyệt đơn
    PENDING --> CANCELLED : Khách tự hủy hoặc Admin hủy (nhập lý do + hoàn kho)
    PROCESSING --> COMPLETED : Admin chốt giao thành công (tính doanh thu)
    PROCESSING --> CANCELLED : Admin hủy (nhập lý do + hoàn kho)
    COMPLETED --> [*] : Đã chốt (Khóa cứng)
    CANCELLED --> [*] : Đã chốt (Khóa cứng)
```

- **Quy tắc chuyển trạng thái (`OrderService.updateOrderStatus`):**
  - Nếu đơn đang ở `COMPLETED` hoặc `CANCELLED`: khóa cứng, chặn mọi yêu cầu đổi trạng thái (`StatusUpdateOutcome.FINALIZED`, thông báo `"Đơn hàng đã chốt, không thể thay đổi trạng thái"`).
  - Luồng hợp lệ một chiều:
    - `PENDING` → chỉ được sang `PROCESSING` hoặc `CANCELLED` (chặn nhảy cóc `PENDING -> COMPLETED`).
    - `PROCESSING` → chỉ được sang `COMPLETED` hoặc `CANCELLED` (chặn chuyển lùi `PROCESSING -> PENDING`).
  - **Hủy đơn & Hoàn kho:** Khi chuyển sang `CANCELLED`, bắt buộc `cancelReason` không rỗng (`MISSING_CANCEL_REASON`), lưu `cancelReason`, cập nhật `updatedAt`/`updatedDate`, và gọi `restoreStockForOrder(order.id)` dùng `ProductRepository.incrementStockAtomically(productId, qty)` trong cùng `@Transactional`.
  - **Khách tự hủy (`cancelOwnPendingOrder`):** Chỉ cho phép hủy khi `order.userId` khớp người dùng hiện tại và trạng thái đang là `PENDING`; tự động hoàn tồn kho và gán lý do mặc định `"Khách hàng tự hủy đơn"` nếu để trống.
  - **Doanh thu:** `OrderRepository.sumCompletedRevenue()` và `findAllCompletedDesc()` chỉ tính các đơn có `status = 'COMPLETED'`.

---

### 4.3. Luồng Xác thực & Phân quyền
- **Đăng ký (`UserService.registerUser` via `POST /register/create`):**
  - Kiểm tra trường bắt buộc, mật khẩu tối thiểu 6 ký tự, `confirmPassword` trùng khớp, kiểm tra trùng `username`, `email`, `phone`.
  - Băm mật khẩu bằng **BCrypt** (`BcryptUtil.bcryptHash(rawPassword)`), gán role mặc định `"USER"`, `avatar = "default.png"`.
- **Đăng nhập (`quarkus-security-jpa` Form Auth):**
  - Entity `User` đánh dấu `@UserDefinition`, `@Username`, `@Password(PasswordType.MCF)`, `@Roles` (`getRoleName()`).
  - Cấu hình trong `application.properties`:
    - `quarkus.http.auth.form.enabled=true`
    - `quarkus.http.auth.form.login-page=/login`
    - `quarkus.http.auth.form.error-page=/login?error=true`
    - `quarkus.http.auth.form.landing-page=/`
  - Quarkus lưu phiên xác thực qua cookie `quarkus-credential`; `POST /logout` (`LogoutResource`) xóa cookie bằng `maxAge(0)` và chuyển hướng `/login`.
- **Phân quyền RBAC:**
  - `quarkus.http.auth.policy.admin-policy.roles-allowed=ADMIN`
  - `quarkus.http.auth.permission.admin.paths=/admin/*` áp dụng `admin-policy`, kết hợp `@RolesAllowed("ADMIN")` trên các class controller quản trị.

---

### 4.4. Luồng Tích hợp AI (`quarkus-langchain4j` + Google Gemini)
Cấu hình chung trong `application.properties`: model `gemini-3.5-flash-lite`, `temperature=0.3`, API key qua `${GEMINI_API_KEY:}`.

1. **Trợ lý Dược sĩ AI (`AiConsultationResource` → `PharmacistAiService` + `PharmacyTools`):**
   - **Đầu vào (`POST /api/ai/consult`):** JSON `ConsultRequest { message, sessionId }`.
   - **Xử lý:** `PharmacistAiService.consult(@MemoryId sessionId, @UserMessage userMessage)` giữ ngữ cảnh hội thoại theo `sessionId`. Hệ thống gắn `@RegisterAiService(tools = PharmacyTools.class)` cung cấp 2 công cụ gọi hàm:
     - `searchProducts(keyword)`: tìm sản phẩm qua `productService.getAvailableProductsForCustomer()` (chỉ lấy thuốc `isActive`, chưa hết hạn và `quantity > 0`), hỗ trợ tìm chính xác hoặc tách token không dấu.
     - `getProductDetails(productId)`: trả chi tiết thuốc; từ chối báo còn hàng/tư vấn bán nếu thuốc đã hết hạn hoặc ngừng kinh doanh.
   - **Đầu ra:** JSON `ConsultResponse { success, reply, sessionId, products }` (tự trích xuất các link `/product/<id>` trong `reply` thành danh sách thẻ `RecommendedProductDto`).

2. **AI Tự động điền thông tin dược phẩm (`AdminProductAiResource` → `ProductAutofillAiService`):**
   - **Đầu vào (`POST /admin/api/products/ai-autofill`, quyền `ADMIN`):** JSON `AutofillRequest { productName, referenceText }`.
   - **Xử lý:** `ProductAutofillAiService.autofill(prompt)` đóng vai Dược sĩ lâm sàng, áp dụng quy tắc chống bịa `registrationNumber` (trả `""` nếu không chắc chắn 100%) và đúng đường dùng theo dạng bào chế.
   - **Đầu ra:** JSON `AutofillResponse { success, message, data: { dosageForm, registrationNumber, usesAndEffects, dosageAndUsage, precautions, storageAndExpiry } }` điền vào 6 ô form Admin kèm cảnh báo kiểm tra lại trước khi lưu.

---

## 5. Các lớp Service & Repository chính (Class Diagram)

### 5.1. Tầng Service (`com.haui.service`)
| Lớp Service | Phương thức chính |
| :--- | :--- |
| **`UserService`** | `getCurrentUser(SecurityIdentity)`, `getAllUsers()`, `getUserById(Integer)`, `saveUser(User)`, `registerUser(...)`, `updateProfile(...)`, `changePassword(...)`, `deleteUserById(Integer)`, `getOrCreateUserRole(String)` |
| **`CategoryService`** | `getAllCategories()`, `getActiveCategories()`, `ensureDefaultsAndSyncProductCategories()`, `getAllCategoriesWithCounts()`, `saveCategory(...)`, `delete(Integer)`, `seedDefaultCategoriesIfEmpty()` |
| **`ProductService`** | `getAllProducts()`, `getAvailableProductsForCustomer()`, `getProductById(Integer)`, `searchByKeyword(String)`, `searchAvailableByKeyword(String)`, `getRelatedAvailableProducts(Integer, int)`, `filterProducts(Integer, String, String)`, `saveProduct(Product)`, `safeDeleteOrDiscontinue(Integer)`, `countExpiringBefore(Date)`, `findAlertProducts(Date)` |
| **`CartService`** | `getCartByUserId(Integer)`, `getCartCount(User)`, `addToCart(User, int, int)`, `updateQuantity(User, int, int)`, `removeItem(User, int)`, `clearCart(User)` *(chứa `CartValidationException`)* |
| **`OrderService`** | `placeOrder(User, String, String)`, `createManualOrder(...)`, `updateOrderStatus(Long, String, String)`, `cancelOrder(Long, String)`, `cancelOwnPendingOrder(Long, Integer, String)`, `getAllOrdersDesc()`, `getOrdersByUserId(Integer)`, `getOrderProducts(Long)`, `getCompletedRevenue()`, `getAllCompletedOrdersDesc()` *(chứa `StatusUpdateOutcome`, `StatusUpdateResult`, `CheckoutResult`, `InsufficientStockException`, `ExpiredProductException`, `ManualOrderItem`)* |
| **`UploadService`** | `resolveUploadPath(String, String)`, `handleSaveUploadFile(String, FileUpload)` |

### 5.2. Tầng Repository (`com.haui.repository`)
Tất cả implement `PanacheRepositoryBase<Entity, IdType>`:
- **`UserRepository`**: `findByUsername(String)`, `findByEmail(String)`, `findByUsernameOrEmail(String)`, `existsByEmail(String)`, `existsByUsername(String)`, `existsByPhone(String)`, `existsByPhoneAndIdNot(String, Integer)`
- **`RoleRepository`**: `findByName(String)`
- **`CategoryRepository`**: `findAllOrdered()`, `findAllActiveOrdered()`, `findBySlug(String)`, `findBySlugOrName(String)`, `existsByNameIgnoreCaseExcludingId(String, Integer)`, `existsBySlugIgnoreCaseExcludingId(String, Integer)`
- **`ProductRepository`**: `findAllAvailableForCustomer()`, `searchAvailableByKeyword(String)`, `findAvailableByCategoryId(Integer)`, `findRelatedAvailableProducts(Integer)`, `searchByKeyword(String)`, `findByCategoryId(Integer)`, `countByCategoryId(Integer)`, `countGroupedByCategory()`, `findWithoutCategory()`, `countExpiringBefore(Date)`, `findAlertProducts(Date)`, `decrementStockAtomically(Integer, int)`, `incrementStockAtomically(Integer, int)`
- **`CartRepository`**: `findByUserId(Integer)`
- **`CartProductRepository`**: `findByCartAndProduct(Integer, Integer)`, `deleteByProductId(Integer)`
- **`OrderRepository`**: `findAllOrderedDesc()`, `findByStatusOrderedDesc(String)`, `countByStatus(String)`, `sumCompletedRevenue()`, `findRecentOrders(int)`, `findAllCompletedDesc()`, `findByUserIdOrderedDesc(Integer)`
- **`OrderProductRepository`**: `findByOrderId(Long)`, `deleteByProductId(Integer)`

---

## 6. Cấu hình triển khai, SEO & Giám sát

### 6.1. Triển khai Docker (`Dockerfile` & `.dockerignore`)
- **Stage 1 (`builder`):** `maven:3.9-eclipse-temurin-21` — tải offline dependencies (`mvn dependency:go-offline -B`) và đóng gói (`mvn package -DskipTests -B`).
- **Stage 2 (runtime):** `eclipse-temurin:21-jre-alpine` — copy `target/quarkus-app/` (`lib/`, `*.jar`, `app/`, `quarkus/`), tạo `/app/uploads`, `EXPOSE 8080`, biến `JAVA_OPTS="-XX:MaxRAMPercentage=75.0 -Djava.util.logging.manager=org.jboss.logmanager.LogManager"`, khởi chạy `java $JAVA_OPTS -jar /app/quarkus-run.jar`.

### 6.2. Biến môi trường (`application.properties`)
| Biến môi trường | Mặc định (Local) | Mục đích |
| :--- | :--- | :--- |
| `PORT` | `8080` | Cổng HTTP server (`quarkus.http.host=0.0.0.0`) |
| `DB_URL` | `jdbc:mysql://localhost:3306/medifresh?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true` | Chuỗi kết nối MySQL (Local / Aiven MySQL) |
| `DB_USER` | `root` | Tên đăng nhập MySQL |
| `DB_PASS` | `admjnad1` | Mật khẩu MySQL |
| `HIBERNATE_SCHEMA_STRATEGY` | `update` *(profile `%prod`)* | Chiến lược Hibernate DDL ở production (`%dev` cố định `update`) |
| `APP_UPLOAD_DIR` | `uploads` | Thư mục lưu file upload ngoài JAR |
| `GEMINI_API_KEY` | *(rỗng)* | Khóa API Google Gemini cho LangChain4j |

### 6.3. Giám sát (Health Check) & SEO
- **Giám sát (`/health`):** Lớp `HealthResource` cung cấp `GET /health` (trả `200 OK` JSON `{"status":"UP"}`) và `HEAD /health` (trả `200 OK` rỗng), gắn `@PermitAll` và không truy vấn database để UptimeRobot ping định kỳ giữ container trên Render.com không bị ngủ.
- **SEO (`robots.txt`, `sitemap.xml`):** Hiện tại **chưa có** file `robots.txt` và `sitemap.xml` trong `src/main/resources` (chưa cấu hình endpoint hoặc static file SEO tương ứng).
