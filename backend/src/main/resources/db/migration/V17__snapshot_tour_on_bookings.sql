-- =============================================================================
-- V17: Luu ten tour va so ngay ngay tren don dat tour
-- =============================================================================
-- VAN DE:
--
--   1. So cho hoan lai khi huy don duoc tinh tu tours.duration HIEN TAI. Admin
--      sua tour tu 3 ngay xuong 1 ngay sau khi khach da dat thi huy don chi
--      hoan cho cua 1 ngay, 2 ngay con lai mat cho vinh vien.
--   2. Ten tour trong lich su don doc tu bang tours. Tour bi xoa mem thi khong
--      doc duoc nua, du don van con va khach van da tra tien.
--
-- Ca hai la su that TAI LUC DAT, nen phai luu cung don.
--
-- Backfill: cach doc so ngay giong TourDurationUtils.parseDays - tim "N ngay",
-- roi "N tuan" (x7), roi con so dau tien, mac dinh 1, kep trong 1..365. Don cu
-- cua tour da bi sua so ngay truoc migration nay thi khong con cach nao biet
-- con so goc.
-- =============================================================================

ALTER TABLE bookings ADD COLUMN tour_title VARCHAR(200);
ALTER TABLE bookings ADD COLUMN duration_days INTEGER;

UPDATE bookings b
   SET tour_title = t.title,
       duration_days = LEAST(365, GREATEST(1, CASE
           WHEN t.duration ~* '\d+\s*(ngày|ngay|day)'
               THEN LEFT(substring(t.duration FROM '(?i)(\d+)\s*(?:ngày|ngay|day)'), 4)::int
           WHEN t.duration ~* '\d+\s*(tuần|tuan|week)'
               THEN LEFT(substring(t.duration FROM '(?i)(\d+)\s*(?:tuần|tuan|week)'), 4)::int * 7
           WHEN t.duration ~ '\d'
               THEN LEFT(substring(t.duration FROM '(\d+)'), 4)::int
           ELSE 1
       END))
  FROM tours t
 WHERE t.id = b.tour_id;

ALTER TABLE bookings ALTER COLUMN tour_title SET NOT NULL;
ALTER TABLE bookings ALTER COLUMN duration_days SET NOT NULL;
ALTER TABLE bookings
    ADD CONSTRAINT ck_bookings_duration_days CHECK (duration_days >= 1);
