# Huong dan chay lai test kiem kho va duyet phieu

## 1. Can chuan bi

- Checkout nhanh `develop` (bo code tai lieu nay duoc lap tren commit `c81f122`).
- .NET SDK phu hop target `net10.0`, SQL Server TEST/UAT va cau hinh ket noi API.
- Android Studio/Android SDK, Java/Gradle wrapper va mot emulator co camera hoac dien thoai Android that.
- Tai khoan TEST: nguoi kiem dem, Manager/Admin duyet va mot tai khoan khong co quyen duyet. Lay thong tin dang nhap tu quan tri TEST; khong dung tai khoan production.
- San pham TEST co barcode that trong database; ky kiem kho `Open`; phieu nhap/xuat `PENDING`.

> **An toan du lieu:** khong chay cac test tao/duyet phieu tren production. Ghi ton kho truoc test va tao du lieu co the doi chieu/xoa theo quy trinh TEST. Khong cap nhat truc tiep database de gia lap ket qua.

## 2. Cap nhat code

Neu ban dang o nhanh develop va khong co thay doi local can giu:

```powershell
git status --short --branch
git pull --ff-only origin develop
git rev-parse --short HEAD
```

Neu co thay doi local, bao dam da luu/commit hoac backup truoc khi pull; khong bo thay doi local bang reset/checkout.

## 3. Chay backend test

Tu thu muc goc repository:

```powershell
dotnet test SupermarketAPI.Tests\SupermarketAPI.Tests.csproj
```

Dotnet se restore package neu can. Ket qua xUnit se hien tong so pass/fail. O commit duoc lap tai lieu, co mot test fail do khac capitalization `Pending` va `PENDING`; xem [test-report.md](./test-report.md). Khong bo qua fail nay khi ghi ket qua dot chay moi.

De chay API cho TEST, dung cau hinh database TEST cua nhom va khong hien thi/commit chuoi ket noi:

```powershell
dotnet run --project Back-end\SupermarketAPI.csproj
```

Dam bao API health/Swagger phan hoi tren may chu truoc khi mo app.

## 4. Chay Android unit va instrumentation tests

Tu thu muc goc repository:

```powershell
.\Front-end\gradlew.bat -p .\Front-end testDebugUnitTest
```

Can Android SDK duoc cau hinh bang `ANDROID_HOME` hoac `Front-end\local.properties` voi `sdk.dir` tro toi Android SDK. Khong dua `local.properties` co duong dan may ca nhan vao commit.

Kiem tra thiet bi:

```powershell
adb devices
```

Sau khi emulator/dien thoai hien trang thai `device`, chay:

```powershell
.\Front-end\gradlew.bat -p .\Front-end connectedDebugAndroidTest
```

Test camera can cap quyen camera va nen chay tren dien thoai that. Test instrumentation hien co mot so luong test du lieu/API co dinh; chi chay voi backend va database TEST.

## 5. Ket noi app voi API

- Emulator Android truy cap may host qua `10.0.2.2`; app hien dang dat API base URL mac dinh `http://10.0.2.2:5028/`.
- Dien thoai that khong dung duoc dia chi emulator `10.0.2.2`. Cho dien thoai va may API cung mang, dung IP LAN cua may API va port dang mo. Neu phai sua base URL de test, chi sua tam thoi va khong commit thay doi cau hinh local.
- Bat backend truoc, mo app sau; dang nhap bang tai khoan TEST va xac nhan danh sach san pham/ky kiem kho tai duoc.

## 6. Thuc hien ST-4.02.8 - quet va focus dung san pham

1. Vao **Kiểm kho**, mo mot ky dang kiem va ghi lai ma ky.
2. Tim san pham trong danh sach co barcode trung khop database. Neu can, chon san pham o gan cuoi danh sach de thay ro thao tac cuon.
3. Bam icon quet ma vach; cap quyen camera khi duoc hoi.
4. Dua barcode vao vung nhan dien, dieu chinh khoang cach/goc den khi camera doc ma.
5. Xac nhan dialog dong, app cuon toi dung card, card duoc highlight va snackbar hien dung ten/SKU.
6. Quet barcode hop le cua san pham khong thuoc ky; xac nhan app khong highlight nham.
7. Ghi ro neu camera khong lay net (autofocus), ML Kit khong doc ma, hay app doc ma nhung match sai item. Chup anh man hinh va ghi model dien thoai/Android neu gap loi.

## 7. Thuc hien ST-4.02.9 - chenh lech va mau

Voi san pham ton ly thuyet `E = 10`, nhap lan luot:

| So dem thuc te | Ket qua can thay |
| ---: | --- |
| 7 | `-3 (Hụt)`, badge do |
| 13 | `+3 (Dư)`, badge xanh duong |
| 10 | `0 (Khớp)`, badge xanh la |
| xoa het noi dung | `Chưa đếm`; dong chua duoc tinh la da dem so 0 |

Ghi lai `E`, `ActualQuantity`, `Difference`, nhan dien mau va screenshot. Dung nut tang/giam hoac ban phim so; khong nhap so am.

## 8. Thuc hien ST-4.02.10 - luu nhap va gui ket qua

1. Tren ky `Open` co it nhat hai san pham, nhap so luong cho mot dong va de dong con lai trong.
2. Bam **LƯU NHÁP**; cho thong bao thanh cong.
3. Thoat/mo lai chi tiet ky. Xac nhan dong da nhap con so cu, dong bo trong chua dem; session van `Open`.
4. Thu bam **HOÀN THÀNH & GỬI** khi con dong trong; xac nhan khong dong ky va hien canh bao.
5. Dien so dem cho tat ca dong, bam **HOÀN THÀNH & GỬI** va xac nhan.
6. Mo lai ky: status `Closed`, khong sua duoc; ghi `CompletedAt`.
7. Chay hai truy van SQL read-only trong [test-cases.md](./test-cases.md), loc theo ma ky va kiem tra `ActualQuantity`, `Difference`, `Status`, `CompletedAt`.

## 9. Thuc hien ST-3.04.8 - ton kho va quyen duyet

1. Chon mot san pham TEST, ghi lai `StockQuantity = S`.
2. Tao phieu nhap so luong `Q`; truoc khi duyet, kiem tra status `PENDING` va ton van `S`.
3. Duyet bang tai khoan Manager/Admin; kiem tra status `APPROVED`, ton moi `S + Q`.
4. Tao phieu xuat voi `Q` nho hon/equal ton; xac nhan ton khong doi khi `PENDING`; duyet va kiem tra ton moi `S - Q`.
5. Thu duyet lai mot phieu da `APPROVED`; phai bi tu choi va ton khong doi them.
6. Dang nhap tai khoan khong co quyen va thu duyet phieu `PENDING`; phai bi tu choi (HTTP 403/bao loi phan quyen), phieu va ton kho khong doi.
7. Chi tren TEST, thu phieu xuat vuot ton; API phai tu choi, khong de ton am.
8. Doi chieu tung phieu theo SQL trong [test-cases.md](./test-cases.md). Ghi ma phieu, ton truoc/sau va vai tro tai khoan; khong luu token/secret vao report.

## 10. Ghi ket qua va bao loi

- Dien tung dong trong bang ket qua cua [test-cases.md](./test-cases.md): `Pass`, `Fail`, `Blocked` hoac `Not Run`.
- Dinh kem screenshot/log da an token, email ca nhan va chuoi ket noi.
- Neu khac expected: ghi buoc tai hien, ma phieu/session, expected/actual va thiet bi; khong sua database truc tiep de lam test pass.
- Cap nhat report sau khi da chay lai. Bao cao chi ket luan Pass khi co evidence tu app va SQL; static code review khong duoc xem la test Pass.
