-- A client can be deactivated: it keeps its history and takes no new tickets.
alter table clients add column active boolean not null default true;

-- Which manager a supervisor reports to. Null: escalations about their team go to every manager.
alter table users add column manager_id bigint references users (id);

-- When someone last started taking tickets again (leave ended early, reactivated, first client). Least loaded uses it
-- so that a person who arrives during the day doesn't start at zero.
alter table agents add column back_at timestamptz;
