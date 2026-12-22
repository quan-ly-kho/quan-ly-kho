# Test Report - ST-4.02.8..ST-4.02.10 va ST-3.04.8

## 1. Thong tin dot kiem thu

| Thuoc tinh | Gia tri |
| --- | --- |
| Ngay chay | 2026-12-23 |
| Nhanh / commit | `develop` / `c81f122` |
| Pham vi | Backend automated tests; ra soat static luong Android; kha nang chay unit/instrumentation Android |
| Database tich hop | Khong ket noi/chay tren database that trong dot nay |

## 2. Tong ket

| Hang muc | Ket qua | Ghi chu |
| --- | --- | --- |
| Backend build va xUnit | **FAIL - 91/92 pass** | Mot assertion cu mong `"Pending"` trong khi API tra `"PENDING"`; chi tiet ben duoi. |
| Android unit tests | **BLOCKED** | Gradle khong tim thay Android SDK (`ANDROID_HOME`/`sdk.dir` chua duoc cau hinh). |
| Android instrumentation / camera tren dien thoai | **NOT RUN** | `adb` khong co trong PATH/khong co thiet bi duoc phat hien. Chua the xac nhan autofocus camera that. |
| ST-4.02.8..10 tren app + SQL Server | **NOT RUN** | Can chay tay tren thiet bi voi API/database TEST. |
| ST-3.04.8 duyet phieu tren app + SQL Server | **NOT RUN** | Unit test hien co kiem tra tao phieu PENDING/ton kho chua doi, chua thay the duoc integration test duyet phieu. |

## 3. Ket qua automated tests

Lenh da chay:

```powershell
dotnet test SupermarketAPI.Tests\SupermarketAPI.Tests.csproj
```

Ket qua: 92 tests; 91 passed, 1 failed, 0 skipped. Backend build thanh cong. Co mot so compiler warning nullable/obsolete; khong phai loi build.

Test that bai:

- `SupermarketAPI.Tests.Epic3.ExportReceiptUnitTests.UT_EXP_01_CreateExportReceipt_WhenValidRequest_CreatesPendingReceiptWithoutDeductingStock`
- Assertion tai `ExportReceiptUnitTests.cs:132`: expected `Pending`, actual `PENDING`.
- Kiem tra trong cung test van xac nhan ton kho chua bi tru khi tao phieu `PENDING`.
- Ket luan: sai lech capitalization trong expectation cua test so voi status dang duoc API luu/tra; chua sua code/test trong dot tao tai lieu nay. Khong ket luan toan bo suite pass.

Android commands:

```powershell
.\Front-end\gradlew.bat -p .\Front-end testDebugUnitTest
adb devices
```

- Gradle dung truoc khi chay test do khong tim thay Android SDK.
- `adb devices` khong chay duoc vi `adb` khong co trong PATH.
- Vi vay khong co ket qua runtime tren camera/emulator de bao cao.

## 4. Ket qua ra soat ma nguon (khong phai ket qua chay test)

- `StocktakeViewModel.onBarcodeScanned` tim barcode hoac SKU, gan `highlightedProductId` va `scrollToIndex`; man hinh cuon toi item va hien border highlight. Day la co so mong doi cho viec “focus dung san pham”.
- Chua thay test tu dong bao phu rieng cho ST-4.02.8..10; camera/vat ly va SQL can xac minh thu cong.
- UI tinh chenh lech tu `actualQty - expectedQty`; am mau do, duong mau xanh duong, 0 mau xanh la, chua nhap mau trung tinh.
- Backend cap nhat so dem khi goi `update-qty`; API `complete` yeu cau tat ca dong da co so dem va chuyen session tu `Open` sang `Closed`.
- Endpoint duyet phieu co transaction, cong/tru `StockQuantity` theo loai phieu va chuyen phieu sang `APPROVED`. Can integration test tren DB TEST de xac nhan persistence thuc te.
- Component scanner bind camera sau va phan tich barcode; dot nay chua co bang chung tren dien thoai ve kha nang auto-focus quang hoc. Can tach loi camera khong lay net khoi loi tim sai item.

## 5. Ket luan va viec can lam truoc khi nghiem thu

**Chua du dieu kien ket luan ST-4.02.8..10 va ST-3.04.8 dat.** Mã nguon co cac nhanh logic chinh, nhung chua co ket qua chay tren thiet bi va database tich hop trong dot nay.

1. Cau hinh Android SDK va ket noi emulator/phone; chay lai Android unit/instrumentation tests.
2. Chay cac test case trong [test-cases.md](./test-cases.md) tren database TEST/UAT.
3. Doi chieu `ActualQuantity`, `Difference`, `Status`, `CompletedAt` va `StockQuantity` bang SQL chi doc.
4. Xu ly expectation `"Pending"`/`"PENDING"` trong backend test va chay lai suite de co ket qua xanh.
5. Cap nhat bang ghi nhan ket qua voi ma phieu/session va evidence sau dot chay thuc te.
