-- =============================================================================
-- V18: Moi ngay khoi hanh la mot DOAN RIENG
-- =============================================================================
-- TRUOC: mot dong tour_schedules la "so cho con lai cua mot ngay duong lich",
-- dung chung cho moi chuyen. Tour 3 ngay di tu 10/1 tru cho ca 10, 11 va 12/1,
-- nen doan 10/1 kin khach la khong ban duoc cac doan 8, 9, 11, 12/1 - du moi
-- doan co xe va huong dan vien rieng.
--
-- SAU: mot dong la MOT DOAN khoi hanh ngay do. Doan do admin mo san, co suc
-- chua rieng, va don dat tour chi tru dung mot dong.
--
-- tours.available_slots tu day khong con ai doc. Cot duoc giu lai de quay lui
-- duoc; xoa bang mot migration sau.
-- =============================================================================

-- 1. So ngay cua tour la mot con so, khong con phai doan tu chu ("2Đ3N" tung bi
--    doc thanh 2 ngay).
ALTER TABLE tours ADD COLUMN duration_days INTEGER;
UPDATE tours
   SET duration_days = LEAST(365, GREATEST(1, CASE
           WHEN duration ~* '\d+\s*(ngày|ngay|day)'
               THEN LEFT(substring(duration FROM '(?i)(\d+)\s*(?:ngày|ngay|day)'), 4)::int
           WHEN duration ~* '\d+\s*(tuần|tuan|week)'
               THEN LEFT(substring(duration FROM '(?i)(\d+)\s*(?:tuần|tuan|week)'), 4)::int * 7
           WHEN duration ~* '\d+\s*n'
               THEN LEFT(substring(duration FROM '(?i)(\d+)\s*n'), 4)::int
           WHEN duration ~ '\d'
               THEN LEFT(substring(duration FROM '(\d+)'), 4)::int
           ELSE 1
       END));
ALTER TABLE tours ALTER COLUMN duration_days SET NOT NULL;
ALTER TABLE tours
    ADD CONSTRAINT ck_tours_duration_days CHECK (duration_days BETWEEN 1 AND 365);

-- 2. Doan khoi hanh
ALTER TABLE tour_schedules ADD COLUMN capacity INTEGER;
ALTER TABLE tour_schedules ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'OPEN';

-- Don con hieu luc ma chua co dong lich cho ngay khoi hanh thi tao cho no
INSERT INTO tour_schedules (tour_id, departure_date, available_slots, version)
SELECT DISTINCT b.tour_id, b.travel_date, 0, 0
  FROM bookings b
 WHERE b.travel_date IS NOT NULL
   AND COALESCE(b.status, '') <> 'CANCELLED'
   AND NOT EXISTS (SELECT 1 FROM tour_schedules s
                    WHERE s.tour_id = b.tour_id AND s.departure_date = b.travel_date);

UPDATE bookings b
   SET schedule_id = s.id
  FROM tour_schedules s
 WHERE b.schedule_id IS NULL
   AND s.tour_id = b.tour_id
   AND s.departure_date = b.travel_date;

-- Dong sinh ra chi vi la ngay thu 2, thu 3 cua mot chuyen khac: khong phai mot
-- ngay khoi hanh, khong don nao tro toi
DELETE FROM tour_schedules s
 WHERE NOT EXISTS (SELECT 1 FROM bookings b WHERE b.schedule_id = s.id);

-- Tinh lai tu chinh cac don: so cho dang luu la ket qua tru theo cach cu. Suc
-- chua khong bao gio nho hon so khach da ban. Ngay chi con don da huy thi dong
-- lai, de admin tu quyet dinh co mo hay khong.
UPDATE tour_schedules s
   SET capacity = GREATEST(x.default_capacity, x.sold),
       available_slots = GREATEST(x.default_capacity, x.sold) - x.sold,
       status = CASE WHEN x.sold > 0 THEN 'OPEN' ELSE 'CLOSED' END
  FROM (SELECT s2.id,
               COALESCE(t.max_people, t.available_slots, 0) AS default_capacity,
               COALESCE(SUM(b.number_of_people)
                        FILTER (WHERE COALESCE(b.status, '') <> 'CANCELLED'), 0) AS sold
          FROM tour_schedules s2
          JOIN tours t ON t.id = s2.tour_id
          LEFT JOIN bookings b ON b.schedule_id = s2.id
         GROUP BY s2.id, t.max_people, t.available_slots) x
 WHERE x.id = s.id;

ALTER TABLE tour_schedules ALTER COLUMN capacity SET NOT NULL;
ALTER TABLE tour_schedules
    ADD CONSTRAINT ck_tour_schedules_status CHECK (status IN ('OPEN', 'CLOSED'));
-- Hoan cho hai lan cho mot don se vuot suc chua: database chan lai thay vi de
-- ban qua so cho that.
ALTER TABLE tour_schedules
    ADD CONSTRAINT ck_tour_schedules_capacity CHECK (available_slots <= capacity);
