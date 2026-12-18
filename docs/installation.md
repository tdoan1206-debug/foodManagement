# Cài đặt và cấu hình

## Yêu cầu

- Windows 10/11 64-bit.
- JDK 21 và `java`/`javac` có trong `PATH`.
- Maven 3.9 trở lên.
- MySQL Server 8.0 đang chạy.

Kiểm tra:

```powershell
java -version
mvn -version
mysql --version
```

## Database mới

Chỉ dùng quy trình này cho database mới hoặc database test riêng. Không chạy lại schema/seed trên database đang chứa dữ liệu cần giữ.

```powershell
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS food_management CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
Get-Content database/schema.sql | mysql -u root -p
Get-Content database/seed.sql | mysql -u root -p
```

Nếu PowerShell không chuyển được input cho MySQL, mở MySQL Workbench/MySQL client và chạy lần lượt `database/schema.sql`, rồi `database/seed.sql`.

`schema.sql` hiện đã chứa `categories.image_path`, vì vậy database mới không cần chạy lại V1. Migration `database/migrations/V1__add_category_image_path.sql` chỉ dành cho database cũ được tạo trước khi có cột này: hãy backup, kiểm tra database đích, rồi chạy migration một lần trên đúng database. Không chạy migration/seed trên database chính đang có dữ liệu nếu chưa được phê duyệt.

## Cấu hình database

Sao chép file mẫu vào thư mục dự án và điền tài khoản local:

```powershell
Copy-Item src/main/resources/database.properties.example database.properties
notepad database.properties
```

Không commit `database.properties`. Mặc định dùng `food_management` tại `localhost:3306`.

Integration test phải dùng database riêng:

```powershell
Copy-Item src/main/resources/database-test.properties.example database-test.properties
notepad database-test.properties
```

File test phải trỏ tới `food_management_test`, không trỏ database chính. Test guard sẽ từ chối database sai.

## Cấu hình Gemini

Không ghi API key vào file, Git hoặc tài liệu. Trên PowerShell:

```powershell
$secureKey = Read-Host "Nhap Gemini API key" -AsSecureString
$plainKey = [System.Net.NetworkCredential]::new("", $secureKey).Password
[Environment]::SetEnvironmentVariable("GEMINI_API_KEY", $plainKey, "User")
Remove-Variable plainKey, secureKey
```

Mở PowerShell mới sau khi lưu. `GEMINI_MODEL` là tùy chọn; mặc định là `gemini-3.1-flash-lite`.

## Ảnh local

Ảnh resource mặc định nằm trong `src/main/resources/images/`. Ảnh người dùng tải qua FileChooser nằm tại thư mục dữ liệu mặc định trong profile người dùng. Có thể đổi root khi chạy:

```powershell
mvn -o -Dfoodmanagement.imageRoot="D:\FoodManagementData\images" javafx:run
```

Không di chuyển hoặc xóa thư mục ảnh nếu database vẫn còn tham chiếu. Khi chuyển máy, sao chép thư mục ảnh dữ liệu và giữ nguyên đường dẫn tương đối trong database.

## Chạy ứng dụng

```powershell
mvn -o javafx:run
```

Trong IntelliJ IDEA, mở `pom.xml`, chọn JDK 21 và chạy Maven goal `javafx:run`.

## Đóng gói Windows

JDK 21 có `jpackage`, nhưng project hiện chưa có Maven shade/assembly plugin. Bản đóng gói cần đưa JAR ứng dụng, dependency runtime JavaFX Windows, MySQL, PDFBox, Gson và BCrypt vào input của `jpackage`, sau đó tạo application image có runtime riêng. Không đưa `database.properties`, `database-test.properties`, `.env` hoặc `GEMINI_API_KEY` vào input.

Application image đã được tạo thành công tại `C:\Users\vuman\AppData\Local\FoodManagementBuild\FoodManagement` với runtime đi kèm, khoảng 167.33 MB/298 file; launcher là `FoodManagement.exe` (479,232 bytes). Không có secret trong image. Launcher đã được gọi thử nhưng thoát mã 1 vì máy chưa có cấu hình `database.properties` hợp lệ/MySQL khả dụng; chưa coi đây là nghiệm thu nghiệp vụ. Chưa tạo installer vì môi trường không có WiX (`wix`, `candle`, `light`).

Sau khi cài, cấu hình có thể đặt tại `%USERPROFILE%\.foodmanagement\database.properties`. Launcher cần JVM option `-Dfoodmanagement.config=C:\Users\<user>\.foodmanagement\database.properties`; application image hiện tại đã được cấu hình theo đường dẫn người dùng máy phát triển. JavaFX cần `--module-path=$APPDIR\lib` và `--add-modules=javafx.controls,javafx.fxml` trong file `.cfg` của launcher.

## Kiểm thử

```powershell
mvn -o clean test
```

Lệnh trên chạy unit/UI smoke test; integration test thường bị skip nếu chưa bật cờ. Sau khi chuẩn bị database test riêng:

```powershell
mvn -o '-Dfoodmanagement.integrationTest=true' test
```

Không dùng database chính để test và không gọi Gemini thật trong test.

## Sao lưu và khôi phục

```powershell
mysqldump -u root -p --databases food_management --result-file=food_management-backup.sql
Get-Item food_management-backup.sql | Select-Object Name,Length
mysql -u root -p < food_management-backup.sql
```

Chỉ khôi phục sau khi xác nhận đúng file backup và database đích. Với database đang có dữ liệu, không chạy `schema.sql`/`seed.sql` thay cho quy trình backup/restore.

## Lỗi thường gặp

- `Communications link failure`: kiểm tra MySQL service, cổng 3306, URL và tài khoản trong `database.properties`.
- Không đăng nhập được: xác nhận đã chạy `seed.sql` trên database mới và dùng đúng tài khoản demo.
- Ảnh không hiện: kiểm tra file tồn tại, `foodmanagement.imageRoot`, quyền đọc và đường dẫn tương đối; ứng dụng sẽ dùng fallback.
- Gemini không hoạt động: kiểm tra `GEMINI_API_KEY` mà không in giá trị key; Internet/provider có thể không khả dụng.
- Maven offline thiếu dependency: chạy Maven online một lần để tải dependency rồi mới dùng `-o`.
