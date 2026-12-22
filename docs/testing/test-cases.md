# Test Cases - ST-4.02.8..ST-4.02.10 va ST-3.04.8

## Quy uoc

- Thuc hien tren app Android ket noi API va database TEST/UAT.
- `SystemQuantity` la ton ly thuyet snapshot; `ActualQuantity` la so dem; `Difference = ActualQuantity - SystemQuantity`.
- Khong cap nhat truc tiep database trong luc test. Cac truy van SQL chi dung de doi chieu sau thao tac.

## ST-4.02 - Kiem kho

| ID | Tien dieu kien / du lieu | Buoc thuc hien | Ket qua mong doi |
| --- | --- | --- | --- |
| ST4028-01 | Ky `Open` co barcode cua san pham nam trong danh sach | Mo chi tiet dem > mo camera > quet barcode san pham o cuoi danh sach | Camera nhan ma; dialog dong; app cuon toi va highlight dung card theo barcode/SKU; thong bao dung ten/SKU. Khong highlight san pham khac. |
| ST4028-02 | Ky `Open`; co barcode hop le nhung san pham khong thuoc ky | Quet barcode do | Khong thay doi danh sach/khong highlight nham; hien thong bao ma khong thuoc ky. |
| ST4028-03 | Dien thoai that co camera sau va quyen camera | Quet barcode tren san pham voi khoang cach va goc doc duoc | Hinh barcode duoc camera lay net du de ML Kit doc; sau khi doc, card san pham dung duoc focus tren giao dien. Neu chi test autofocus camera ma khong doc barcode, ghi ro la loi camera hay loi match du lieu. |
| ST4029-01 | Mot mat hang co `SystemQuantity = 10` | Nhap `ActualQuantity = 7` | `Difference = -3`; badge “Chenh lech: -3 (Hut)” mau do. |
| ST4029-02 | Mot mat hang co `SystemQuantity = 10` | Nhap `ActualQuantity = 13` | `Difference = +3`; badge “Chenh lech: +3 (Du)” mau xanh duong. |
| ST4029-03 | Mot mat hang co `SystemQuantity = 10` | Nhap `ActualQuantity = 10`, sau do xoa trong o nhap | Khi bang nhau: `Difference = 0`, badge mau xanh la. Khi xoa: hien “Chua dem”, khong coi la da dem so 0. |
| ST40210-01 | Ky `Open` co it nhat 2 mat hang | Nhap mot mat hang, bam **LƯU NHÁP**; mo lai ky/refresh chi tiet | API/database ghi dung `ActualQuantity` cho dong da nhap; dong chua nhap van `NULL`; `Status` ky van `Open`; gia tri duoc tai lai dung. |
| ST40210-02 | Ky `Open`, chua nhap so dem nao | Bam **LƯU NHÁP** | App thong bao can nhap it nhat mot mat hang; khong gui payload rong/khong thay doi database. |
| ST40210-03 | Ky `Open`, da nhap tat ca mat hang | Bam **HOÀN THÀNH & GỬI** > xac nhan | Du lieu so dem duoc dong bo; API thanh cong; ky chuyen `Closed`, `CompletedAt` co gia tri; man hinh quay ve danh sach; mo lai chi tiet o che do chi doc. |
| ST40210-04 | Ky `Open` con it nhat mot dong chua dem | Bam **HOÀN THÀNH & GỬI** | Khong chot ky; app bao con mat hang chua dem; database van `Open`, dong do van `NULL`. |
| ST40210-05 | Ky da `Closed` | Thu sua so luong va goi API cap nhat so luong neu co the | UI chi doc; API tu choi cap nhat; `ActualQuantity`, `Difference`, `Status` khong thay doi. |

## ST-3.04.8 - Duyet phieu, ton kho va phan quyen

| ID | Tien dieu kien / du lieu | Buoc thuc hien | Ket qua mong doi |
| --- | --- | --- | --- |
| ST3048-01 | San pham ton `S`; phieu nhap `PENDING` co tong so nhap `Q` | Ghi nhan `S`; tao phieu nhap (neu chua co) va xac nhan ton truoc duyet; dang nhap Manager/Admin, duyet phieu | Truoc duyet ton van `S`; sau duyet ton `S + Q`; phieu `APPROVED`, co nguoi/thoi diem duyet. |
| ST3048-02 | San pham ton `S >= Q`; phieu xuat `PENDING` so luong `Q` | Ghi nhan `S`; duyet phieu xuat bang Manager/Admin | Truoc duyet ton van `S`; sau duyet ton `S - Q`; phieu `APPROVED`. Ton khong bi tru luc tao phieu. |
| ST3048-03 | Phieu da `APPROVED` va co ton kho da cap nhat | Goi lai thao tac duyet cung phieu | API tu choi duyet lap lai; ton kho khong thay doi lan hai. |
| ST3048-04 | Phieu `PENDING`; access token cua Staff/role khong du quyen | Goi endpoint duyet tu app/API | Nhận 403/tu choi; phieu van `PENDING`; ton kho khong thay doi. |
| ST3048-05 | Phieu xuat `PENDING` co so luong lon hon ton hien tai (chi tren TEST) | Thu duyet phieu | API tu choi; ton kho khong bi am/khong bi cap nhat; phieu khong chuyen `APPROVED`. |

## SQL doi chieu (SQL Server)

Thay cac gia tri trong ngoac vuong bang ma phieu/session va ProductID tren TEST. Khong chay cau lenh UPDATE/DELETE.

```sql
-- Trang thai phieu va cac dong giao dich
SELECT r.id, r.receipt_code, r.receipt_type, r.status,
       r.approved_by, r.approved_at,
       d.product_id, d.quantity, p.StockQuantity
FROM inventory_receipts AS r
JOIN receipt_details AS d ON d.receipt_id = r.id
JOIN Products AS p ON p.ProductID = d.product_id
WHERE r.receipt_code = '[RECEIPT_CODE]';

-- So dem, chenh lech tinh boi SQL Server va trang thai ky
SELECT s.SessionID, s.Code, s.Status, s.CompletedAt,
       d.ProductID, d.SystemQuantity, d.ActualQuantity, d.Difference
FROM StocktakeSessions AS s
JOIN StocktakeDetails AS d ON d.SessionID = s.SessionID
WHERE s.Code = '[STOCKTAKE_CODE]';
```

## Bang ghi nhan ket qua

Sao chep bang nay vao phieu chay test va ghi evidence/ma phieu thay cho du lieu nhay cam.

| Test ID | Ket qua (Pass/Fail/Blocked/Not Run) | Evidence / receipt code / session code | Bug ID / ghi chu |
| --- | --- | --- | --- |
| ST4028-01 |  |  |  |
| ST4028-02 |  |  |  |
| ST4028-03 |  |  |  |
| ST4029-01 |  |  |  |
| ST4029-02 |  |  |  |
| ST4029-03 |  |  |  |
| ST40210-01 |  |  |  |
| ST40210-02 |  |  |  |
| ST40210-03 |  |  |  |
| ST40210-04 |  |  |  |
| ST40210-05 |  |  |  |
| ST3048-01 |  |  |  |
| ST3048-02 |  |  |  |
| ST3048-03 |  |  |  |
| ST3048-04 |  |  |  |
| ST3048-05 |  |  |  |
