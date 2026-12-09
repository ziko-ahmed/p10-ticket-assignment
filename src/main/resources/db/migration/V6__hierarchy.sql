-- The hierarchy: manager (stored as ADMIN), supervisors who lead a team, agents.
-- Ops logins become supervisors: supervisors now do what ops did.
update users set role = 'SUPERVISOR' where role = 'OPS';

-- Each agent's team lead. Null: no team yet, so their alerts go to the manager.
alter table agents add column supervisor_id bigint references users (id);

-- Escalations are notifications too; this finds "was this already escalated?" quickly.
create index ix_notifications_ticket on notifications (ticket_id, kind);
