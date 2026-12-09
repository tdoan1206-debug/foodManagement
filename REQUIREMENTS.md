\# VAI TRÒ



Bạn là một Senior Java Developer, Software Architect, Database Engineer và UI/UX Designer có kinh nghiệm xây dựng phần mềm quản lý Desktop.



\# NHIỆM VỤ



Đọc và phân tích tài liệu "Nhóm13\_Phát triển phần mềm ứng dụng.docx" trong thư mục dự án.



Dựa trên tài liệu này, hãy xây dựng từ đầu một ứng dụng Desktop quản lý cửa hàng đồ ăn hoàn chỉnh, có thể chạy và sử dụng thực tế trên Windows.



Không chỉ tạo giao diện mô phỏng. Phải xây dựng đầy đủ mã nguồn, xử lý nghiệp vụ, kết nối cơ sở dữ liệu và lưu trữ dữ liệu thực tế.



\# 1. YÊU CẦU CÔNG NGHỆ



\- Ngôn ngữ lập trình: Java 21.

\- Cơ sở dữ liệu: MySQL 8.

\- Kết nối cơ sở dữ liệu: JDBC.

\- Giao diện Desktop: JavaFX.

\- Quản lý dự án: Maven.

\- Kiến trúc: MVC kết hợp Service và DAO.

\- Hệ điều hành mục tiêu: Windows.

\- Ngôn ngữ giao diện: Tiếng Việt.

\- Đơn vị tiền tệ: VNĐ.

\- Múi giờ: Asia/Ho\_Chi\_Minh.



Không sử dụng Java Swing.



Không sử dụng SQL Server.



Không xây dựng ứng dụng Web.



Không sử dụng ReactJS, Spring Boot hoặc yêu cầu mở trình duyệt để sử dụng phần mềm.



\# 2. YÊU CẦU GIAO DIỆN



Thiết kế giao diện hiện đại, chuyên nghiệp, dễ sử dụng, phù hợp với phần mềm quản lý nhà hàng và cửa hàng đồ ăn.



\- Thanh menu điều hướng bên trái.

\- Khu vực nội dung chính bên phải.

\- Màu sắc đồng nhất.

\- Các nút bấm có biểu tượng phù hợp.

\- Bảng dữ liệu dễ đọc.

\- Hỗ trợ thay đổi kích thước cửa sổ.

\- Có hộp thoại xác nhận trước khi xóa dữ liệu.

\- Có thông báo thành công hoặc thất bại.

\- Kiểm tra dữ liệu nhập vào.

\- Không để giao diện bị treo khi truy vấn cơ sở dữ liệu.



\# 3. CHỨC NĂNG HỆ THỐNG



\## 3.1. Đăng nhập và bảo mật



\- Đăng nhập bằng tên tài khoản và mật khẩu.

\- Đăng xuất.

\- Đổi mật khẩu.

\- Phân quyền Admin và nhân viên.

\- Băm mật khẩu bằng BCrypt.

\- Kiểm tra trạng thái tài khoản.

\- Không lưu mật khẩu dạng văn bản thuần.

\- Kiểm tra quyền tại tầng xử lý nghiệp vụ, không chỉ ẩn nút trên giao diện.



\## 3.2. Dashboard



Hiển thị dữ liệu thực tế từ MySQL:



\- Doanh thu hôm nay.

\- Tổng số hóa đơn.

\- Số bàn đang phục vụ.

\- Số bàn còn trống.

\- Tổng số món ăn.

\- Biểu đồ doanh thu.

\- Danh sách hóa đơn gần đây.

\- Món ăn bán chạy.



\## 3.3. Quản lý bàn ăn



\- Thêm bàn.

\- Sửa thông tin bàn.

\- Xóa hoặc ngừng sử dụng bàn.

\- Tìm kiếm bàn.

\- Quản lý tên bàn, sức chứa và ghi chú.

\- Hiển thị trạng thái còn trống hoặc đang phục vụ.

\- Không cho phép xóa bàn đang phục vụ hoặc làm mất dữ liệu lịch sử.

\- Tự động cập nhật trạng thái bàn khi gọi món và thanh toán.



\## 3.4. Quản lý danh mục



\- Thêm danh mục.

\- Sửa danh mục.

\- Xóa hoặc ngừng sử dụng danh mục.

\- Phân loại món ăn và đồ uống.



\## 3.5. Quản lý món ăn



\- Thêm món ăn.

\- Sửa món ăn.

\- Xóa hoặc ngừng kinh doanh món ăn.

\- Tìm kiếm theo tên.

\- Lọc theo danh mục.

\- Quản lý giá bán.

\- Quản lý hình ảnh.

\- Quản lý mô tả.

\- Quản lý trạng thái kinh doanh.

\- Quản lý thời gian khuyến mại.

\- Không cho phép xóa món đang được đặt.

\- Bảo toàn dữ liệu hóa đơn lịch sử.



\## 3.6. Quản lý bán hàng



\- Chọn bàn ăn.

\- Hiển thị danh sách món ăn.

\- Tìm kiếm và lọc món ăn.

\- Thêm món vào đơn hàng.

\- Thay đổi số lượng.

\- Xóa món khỏi đơn chưa thanh toán.

\- Ghi chú món ăn.

\- Tự động tính tổng tiền.

\- Lưu đơn hàng vào MySQL.

\- Mở lại đơn hàng chưa thanh toán.

\- Đảm bảo mỗi bàn chỉ có một đơn hàng đang phục vụ tại một thời điểm.



\## 3.7. Thanh toán



\- Hiển thị chi tiết đơn hàng.

\- Tính tổng tiền.

\- Áp dụng giảm giá hợp lệ.

\- Nhập số tiền khách đưa.

\- Tính tiền thừa.

\- Hỗ trợ tiền mặt và ghi nhận chuyển khoản.

\- Xác nhận thanh toán.

\- Tạo hóa đơn.

\- Cập nhật trạng thái bàn về còn trống.

\- Sử dụng database transaction để đảm bảo tính toàn vẹn dữ liệu.

\- Ngăn thanh toán trùng lặp.



\## 3.8. Quản lý hóa đơn



\- Hiển thị danh sách hóa đơn.

\- Tìm kiếm theo mã hóa đơn.

\- Lọc theo ngày.

\- Xem chi tiết hóa đơn.

\- Hiển thị nhân viên thanh toán.

\- Hiển thị danh sách món ăn và số lượng.

\- Xuất hóa đơn PDF hỗ trợ tiếng Việt.

\- Cho phép in hóa đơn.



\## 3.9. Thống kê doanh thu



\- Thống kê theo ngày.

\- Thống kê theo tháng.

\- Thống kê theo năm.

\- Thống kê theo khoảng thời gian.

\- Biểu đồ doanh thu.

\- Thống kê món ăn bán chạy.

\- Thống kê số lượng hóa đơn.

\- Chỉ tính doanh thu từ đơn hàng đã thanh toán.



\## 3.10. Quản lý nhân viên



\- Thêm tài khoản nhân viên.

\- Sửa thông tin nhân viên.

\- Khóa hoặc mở khóa tài khoản.

\- Tìm kiếm nhân viên.

\- Phân quyền Admin và nhân viên.

\- Đặt lại mật khẩu.

\- Bảo toàn lịch sử giao dịch của nhân viên.



\# 4. THIẾT KẾ CƠ SỞ DỮ LIỆU MYSQL



Tạo database có tên food\_management.



Thiết kế tối thiểu các bảng:



\- roles

\- users

\- restaurant\_tables

\- categories

\- foods

\- orders

\- order\_details

\- invoices

\- promotions



Có thể bổ sung bảng nếu cần thiết.



Yêu cầu:



\- Có khóa chính và khóa ngoại.

\- Có ràng buộc UNIQUE và NOT NULL phù hợp.

\- Sử dụng InnoDB.

\- Sử dụng utf8mb4 để hỗ trợ tiếng Việt.

\- Sử dụng DECIMAL cho dữ liệu tiền tệ.

\- Lưu giá bán tại thời điểm đặt món.

\- Sử dụng PreparedStatement để phòng chống SQL Injection.

\- Sử dụng transaction cho các nghiệp vụ quan trọng.

\- Tạo index phù hợp.

\- Không lưu thông tin kết nối và mật khẩu MySQL trực tiếp trong mã nguồn.



Tạo các file:



\- database/schema.sql

\- database/seed.sql



Cung cấp dữ liệu mẫu gồm tài khoản, bàn ăn, danh mục, món ăn và hóa đơn.



\# 5. CẤU TRÚC DỰ ÁN

Hãy trực tiếp tạo các thư mục và file cần thiết trong thư mục dự án theo cấu trúc sau:



```text

FoodManagement/

├── database/

│   ├── schema.sql

│   └── seed.sql

├── docs/

│   ├── requirements.md

│   ├── architecture.md

│   ├── usecase.md

│   ├── sequence.md

│   ├── class-diagram.md

│   ├── erd.md

│   └── testing.md

├── src/

│   ├── main/

│   │   ├── java/

│   │   │   └── com/foodmanagement/

│   │   │       ├── Main.java

│   │   │       ├── config/

│   │   │       ├── model/

│   │   │       ├── dao/

│   │   │       ├── service/

│   │   │       ├── controller/

│   │   │       ├── security/

│   │   │       ├── exception/

│   │   │       └── util/

│   │   └── resources/

│   │       ├── fxml/

│   │       ├── css/

│   │       ├── images/

│   │       ├── icons/

│   │       ├── fonts/

│   │       └── database.properties.example

│   └── test/

│       ├── java/

│       └── resources/

├── scripts/

│   ├── run.bat

│   └── build-installer.bat

├── pom.xml

├── .gitignore

├── PLAN.md

├── PROGRESS.md

└── README.md

```



\## Trách nhiệm của từng thành phần



\- config: Cấu hình ứng dụng và kết nối MySQL.

\- model: Các lớp đối tượng dữ liệu.

\- dao: Truy vấn và thao tác với MySQL thông qua JDBC.

\- service: Xử lý logic nghiệp vụ.

\- controller: Điều khiển giao diện và tiếp nhận thao tác người dùng.

\- security: Xác thực, phân quyền và bảo mật mật khẩu.

\- exception: Xử lý ngoại lệ.

\- util: Các hàm hỗ trợ, định dạng tiền tệ, ngày giờ và xuất PDF.

\- fxml: Các màn hình giao diện JavaFX.

\- css: Định dạng và thiết kế giao diện.

\- images: Hình ảnh món ăn và tài nguyên giao diện.

\- icons: Biểu tượng ứng dụng.

\- fonts: Font chữ hỗ trợ tiếng Việt.

\- database: Các file SQL khởi tạo cơ sở dữ liệu.

\- docs: Tài liệu phân tích, thiết kế và kiểm thử.

\- scripts: Các script chạy và đóng gói ứng dụng trên Windows.

\- test: Các bài kiểm thử phần mềm.



\## Yêu cầu tổ chức mã nguồn



\- Áp dụng kiến trúc MVC kết hợp Service và DAO.

\- Tách biệt giao diện, nghiệp vụ và truy vấn cơ sở dữ liệu.

\- Sử dụng FXML và CSS để xây dựng giao diện JavaFX.

\- Không sử dụng Java Swing.

\- Không xây dựng ứng dụng Web.

\- Không viết toàn bộ chương trình trong một file Java.

\- Không hardcode mật khẩu MySQL.

\- Không tạo các file rỗng hoặc chức năng giả chỉ để hoàn thành cấu trúc thư mục.

\- Các thành phần phải được liên kết và hoạt động thực tế.

\- Có thể bổ sung các thư mục hoặc file cần thiết nếu phù hợp với kiến trúc hệ thống.

\- Nếu thư mục dự án đã tồn tại, sử dụng trực tiếp thư mục đó, không tạo thêm một thư mục FoodManagement lồng bên trong.

\- Sau khi hoàn thành, kiểm tra lại toàn bộ cấu trúc, biên dịch dự án, chạy kiểm thử và sửa lỗi.

\- Ghi rõ mọi thay đổi kiến trúc trong tài liệu dự án.



\# 6. YÊU CẦU KIỂM THỬ



Viết và thực hiện kiểm thử cho:



\- Kết nối MySQL.

\- Đăng nhập đúng và sai.

\- Phân quyền.

\- Thêm, sửa, xóa bàn.

\- Thêm, sửa, xóa món ăn.

\- Tạo đơn hàng.

\- Cập nhật số lượng món.

\- Tính tổng tiền.

\- Thanh toán.

\- Thanh toán trùng lặp.

\- Xuất hóa đơn.

\- Thống kê doanh thu.

\- Kiểm tra tính toàn vẹn dữ liệu.

\- Xử lý mất kết nối cơ sở dữ liệu.



Không tuyên bố chức năng đã hoạt động nếu chưa kiểm thử thực tế.



\# 7. SẢN PHẨM BÀN GIAO



\- Toàn bộ mã nguồn Java.

\- File pom.xml.

\- File SQL tạo cơ sở dữ liệu.

\- File SQL dữ liệu mẫu.

\- File cấu hình mẫu.

\- File README.md bằng tiếng Việt.

\- Hướng dẫn cài đặt MySQL.

\- Hướng dẫn cấu hình database.

\- Hướng dẫn chạy bằng IntelliJ IDEA.

\- Hướng dẫn chạy bằng Maven.

\- Hướng dẫn đóng gói ứng dụng Desktop.

\- Hướng dẫn tạo bộ cài Windows bằng jpackage.

\- Tài liệu phân tích thiết kế.

\- Use Case Diagram.

\- Sequence Diagram.

\- Class Diagram.

\- ERD.

\- Báo cáo kết quả kiểm thử.



\# 8. QUY TRÌNH THỰC HIỆN



Bước 1: Đọc và phân tích tài liệu gốc.



Bước 2: Kiểm tra môi trường lập trình hiện tại.



Bước 3: Lập kế hoạch thực hiện trong file PLAN.md.



Bước 4: Thiết kế kiến trúc và cơ sở dữ liệu.



Bước 5: Khởi tạo dự án Maven.



Bước 6: Xây dựng kết nối MySQL.



Bước 7: Xây dựng các lớp Model, DAO và Service.



Bước 8: Xây dựng giao diện JavaFX.



Bước 9: Hoàn thiện toàn bộ chức năng.



Bước 10: Biên dịch, kiểm thử và sửa lỗi.



Bước 11: Viết tài liệu hướng dẫn và đóng gói.



\# 9. NGUYÊN TẮC LÀM VIỆC



\- Chủ động tạo và chỉnh sửa file trong thư mục dự án.

\- Không chỉ trả lời bằng lý thuyết hoặc đoạn code minh họa.

\- Không tạo chức năng giả hoặc dữ liệu giả thay cho nghiệp vụ thực tế.

\- Dữ liệu mẫu chỉ được sử dụng để khởi tạo và kiểm thử.

\- Không bỏ qua các lỗi biên dịch.

\- Kiểm tra mã nguồn sau mỗi giai đoạn.

\- Không tự ý thay đổi công nghệ đã thống nhất.

\- Không xóa dữ liệu MySQL hiện có của người dùng.

\- Không yêu cầu cung cấp mật khẩu thật trong cuộc trò chuyện.

\- Nếu thiếu môi trường hoặc quyền thực thi, ghi rõ trở ngại và hướng dẫn cách xử lý.

\- Duy trì file PROGRESS.md ghi lại công việc đã hoàn thành, công việc còn lại và kết quả kiểm thử.

\- Phân biệt rõ chức năng đã triển khai, đã kiểm thử và chưa kiểm thử.



Hãy bắt đầu bằng việc kiểm tra thư mục dự án, đọc tài liệu báo cáo, lập kế hoạch và trực tiếp xây dựng sản phẩm.

