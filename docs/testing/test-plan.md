# Test Plan - ST-4.02.8..ST-4.02.10 va ST-3.04.8

## 1. Thong tin chung

| Thuoc tinh | Gia tri |
| --- | --- |
| Phien ban code | `develop` - commit `c81f122` |
| Ngay lap ke hoach | 2026-12-23 |
| Pham vi | Quet barcode kiem kho; tinh chenhlech; luu nhap/gui ket qua; tinh toan ven ton kho sau duyet phieu nhap/xuat; phan quyen |
| Tai lieu lien quan | [test-cases.md](./test-cases.md), [test-report.md](./test-report.md), [test-guide.md](./test-guide.md) |

## 2. Muc tieu

- Xac nhan barcode tu camera tim dung san pham trong ky kiem kho va giao dien tu dong cuon/to sang dong san pham do.
- Xac nhan `chenh lech = so luong thuc te - so luong ly thuyet` va mau canh bao tuong ung.
- Xac nhan luu nhap cap nhat `ActualQuantity` (actual_qty), khong dong ky; gui ket qua luu du lieu va chuyen trang thai sang `Closed`.
- Xac nhan duyet phieu nhap/xuat cap nhat ton kho dung mot lan, trang thai phieu dung va nguoi khong co quyen khong the duyet.

## 3. Pham vi kiem thu

### Trong pham vi

- ST-4.02.8: quet ma barcode bang camera dien thoai; doi chieu san pham, cuon va highlight dung card.
- ST-4.02.9: nhap so dem thap hon, cao hon va bang ton ly thuyet; kiem tra gia tri va mau.
- ST-4.02.10: luu nhap, tai lai de kiem tra du lieu, gui ket qua, trang thai va tinh khong the sua sau khi chot.
- ST-3.04.8: ton kho truoc/sau khi duyet phieu nhap va xuat; trang thai phieu; quyen Manager/Admin va tu choi vai tro khong du quyen.
- Kiem thu hoi quy backend hien co.

### Ngoai pham vi

- Hieu nang camera tren nhieu hang may, do sang/toi va cac loai ma vach ngoai barcode du lieu test.
- Kiem thu push notification, thong ke va cac chuc nang khong lien quan.
- Xac nhan bang chung tren production. Chi dung database TEST/UAT tach biet.

## 4. Cach tiep can va du lieu

1. Chay unit test backend.
2. Chay unit/instrumentation test Android neu may co Android SDK va emulator/thiet bi.
3. Kiem thu tich hop thu cong tren dien thoai that voi API va SQL Server TEST.
4. Ghi nhan ton kho truoc thao tac va sau thao tac; dung SQL chi doc de doi chieu.
5. Tao phieu kiem kho va phieu giao dich rieng cho moi lan chay. Khong sua truc tiep database de tao ket qua mong doi.

Du lieu can chuan bi:

- It nhat mot san pham dang hoat dong, co barcode duy nhat va thuoc ky kiem kho dang `Open`.
- Mot ky kiem kho co san pham voi ton ly thuyet lon hon 0 de thu ca thieu va du.
- Tai khoan TEST cho nguoi tao/kiem dem, Manager/Admin duyet va mot tai khoan khong co quyen duyet.
- Mot phieu nhap va mot phieu xuat dang `PENDING`; luong xuat can co ton kho du de khong kich hoat loi vuot ton.

## 5. Dieu kien bat dau / ket thuc

### Bat dau

- Da cap nhat `develop` va xac nhan dung commit.
- API truy cap duoc tu dien thoai/emulator; database la TEST/UAT va co backup/du lieu co the khoi phuc.
- Da cap quyen camera; barcode tren san pham khop voi barcode trong database.
- Cac tai khoan co vai tro dung va da kiem tra dang nhap.

### Ket thuc

- Moi test case co ket qua Pass/Fail/Blocked/Not Run va evidence.
- SQL xac nhan ton kho, so dem thuc te, chenh lech va trang thai phieu/ky.
- Khong con sai lech ton kho khong giai thich duoc.
- Loi moi truong va loi co san tren suite duoc tach khoi ket luan nghiem thu.

## 6. Tieu chi chap nhan

- Barcode hop le chi highlight/cuon toi dung san pham; barcode khong thuoc ky khong duoc highlight nham.
- Khi `ActualQuantity < SystemQuantity`, chenh lech am va badge canh bao do; khi lon hon, chenh lech duong va badge xanh duong; bang nhau, chenh lech 0 va badge xanh la; chua nhap hien thi “Chua dem”.
- Luu nhap ghi dung actual quantity, giu ky `Open`; dong khac chua dem tiep tuc la `NULL`.
- Gui ket qua chi thanh cong neu da dem tat ca dong; du lieu duoc luu truoc khi dong ky, `CompletedAt` co gia tri; ky da dong khong sua duoc.
- Phieu `PENDING` khong thay doi ton kho. Duyet nhap cong dung so luong, duyet xuat tru dung so luong, trang thai sang `APPROVED`; khong the duyet lap lai.
- Tai khoan khong co quyen nhan HTTP 403/tu choi thao tac va khong co thay doi database.

## 7. Rui ro / luu y

- CameraX/ML Kit va autofocus quang hoc can duoc xac nhan tren dien thoai that; unit test ViewModel khong thay the duoc buoc nay.
- App hien cau hinh API mac dinh cho Android emulator (`10.0.2.2:5028`). Dien thoai that can dung dia chi LAN cua may chay API; khong xem `10.0.2.2` la dia chi truy cap duoc tu dien thoai.
- Cot chenh lech trong SQL Server la computed column; chi doi chieu, khong cap nhat truc tiep.
- Tao va duyet phieu lam thay doi database. Chi thao tac tren database TEST/UAT.
- Hien co sai lech mot assertion trong backend test: test mong `Pending`, API tra `PENDING`; xem [test-report.md](./test-report.md).
