-- Ops do what supervisors did, so supervisor logins become ops logins.
update users set role = 'OPS' where role = 'SUPERVISOR';
alter table agents drop column supervisor_id;

update tickets set status = 'IN_QUEUE' where status = 'AWAITING_SUPERVISOR';

-- What a ticket is about, so people see more than an ID. Both optional.
alter table tickets add column subject varchar(200);
alter table tickets add column customer varchar(100);
