-- A leave can cover a whole day, a morning or an afternoon. Half days are always a single date.
alter table leaves add column day_part varchar(10) not null default 'FULL';
alter table leaves add constraint ck_leaves_half_day check (day_part = 'FULL' or start_date = end_date);
