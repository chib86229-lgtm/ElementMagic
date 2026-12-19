# Element Magic (bản test) - Fabric 1.21.1

## Cách có file .jar
**Cách A - GitHub (không cần cài gì):**
1. Tạo repo GitHub mới, upload toàn bộ thư mục này (giữ nguyên cả thư mục `.github`).
2. Vào tab **Actions** -> workflow **build** chạy xong -> tải artifact `elementmagic-jar`.
3. Giải nén lấy file `elementmagic-0.1.0.jar` (không lấy file `-sources`).

**Cách B - trên máy:** cài JDK 21 + Gradle 8.10, mở terminal trong thư mục này, chạy `gradle build`.
File nằm ở `build/libs/elementmagic-0.1.0.jar`.

## Cài vào game
- Cài Fabric Loader cho 1.21.1 + **Fabric API** (bản 1.21.1).
- Bỏ file .jar vào thư mục `mods`.

## Cách chơi
- Vào thế giới là được random ma pháp. `/magic info` xem, `/magic reroll` random lại,
  `/magic set fire 5` (hoặc ice, none; số 1-5 là độ hiếm) để test.
- Phím: Z X C V B = chiêu 1-5 (đổi trong Controls).
- Lửa chiêu 1: giữ Shift để cường hóa quả cầu.
