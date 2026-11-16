# Lab 10 — Phát triển ứng dụng di động (52300036)

Thư mục `52300036_lab10` là project Android Studio hoàn chỉnh (Java, Gradle, AndroidX) bao gồm cả **Bài 01** và **Bài 02**.

## Cấu trúc chính
- `MainActivity.java`: Màn hình chính cho phép mở nhanh Bài 01 hoặc Bài 02.
- `MapsActivity.java` (**Bài 01**):
  - Sử dụng `MapView` (`com.google.android.gms.maps.MapView`) và `FusedLocationProviderClient` để lấy vị trí GPS hiện tại.
  - Dùng `Geocoder` để phân giải tọa độ thành tên địa điểm/địa chỉ cụ thể và hiển thị trên `Marker` (`showInfoWindow()`).
  - Lắng nghe `LocationCallback` định kỳ mỗi 3 giây / khi di chuyển $\ge 2\text{m}$ để tự động cập nhật vị trí Marker và camera trên bản đồ.
- `Covid19Activity.java` & `CountryListActivity.java` (**Bài 02**):
  - Mặc định hiển thị thống kê toàn thế giới (`All Countries`): `Confirmed`, `Recovered`, `Critical`, `Deaths` và thời gian cập nhật `lastUpdate`.
  - Bấm icon menu trên thanh Toolbar để mở danh sách quốc gia, tìm kiếm và chọn quốc gia (ví dụ: `Australia`) để xem số liệu riêng của quốc gia đó.
  - Hỗ trợ trực tiếp RapidAPI (`https://covid-19-data.p.rapidapi.com/totals`, `/help/countries`, `/country?name=...`), đồng thời tự động dùng API tương đương `disease.sh` nếu chưa cấu hình RapidAPI Key.

## Hướng dẫn mở và chạy trên Android Studio
1. Mở **Android Studio** -> chọn **File > Open...** -> chọn thư mục `52300036_lab10`.
2. Chờ Android Studio thực hiện **Gradle Sync** hoàn tất.
3. Mở file `app/src/main/res/values/strings.xml`:
   - Thay `YOUR_GOOGLE_MAPS_API_KEY` bằng API Key **Maps SDK for Android** của bạn từ Google Cloud Console.
   - *(Tùy chọn)* Thay `YOUR_RAPIDAPI_KEY` bằng RapidAPI Key từ `https://rapidapi.com/Gramzivi/api/covid-19-data` (hoặc nhập trực tiếp trong menu dấu 3 chấm `Set RapidAPI Key` khi chạy app).
4. Chọn máy ảo Android Emulator (khuyến nghị API 33/34 có Google Play) hoặc điện thoại thật -> bấm **Run (Shift + F10)**.
5. Để kiểm tra tính năng **tự động cập nhật khi di chuyển thiết bị** ở Bài 01 trên Emulator:
   - Mở biểu tượng `...` (**Extended Controls**) trên thanh công cụ bên cạnh Emulator -> chọn tab **Location** -> chọn tuyến đường hoặc đổi tọa độ và nhấn **Set Location** / **Play Route**.
