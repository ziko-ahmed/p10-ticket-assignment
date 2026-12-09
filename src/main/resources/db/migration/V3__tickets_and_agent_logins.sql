alter table users add column agent_id varchar(40) references agents (id);
create unique index ux_users_agent on users (agent_id) where agent_id is not null;

create table tickets (
    ticket_id   varchar(100) primary key,
    client_id   varchar(40)  not null references clients (id),
    ticket_type varchar(40)  not null,
    agent_id    varchar(40)  not null references agents (id),
    status      varchar(30)  not null,
    assigned_at timestamptz  not null,
    updated_at  timestamptz  not null
);

create index ix_tickets_agent_status on tickets (agent_id, status);

-- Tickets assigned before this table existed start as not started.
insert into tickets (ticket_id, client_id, ticket_type, agent_id, status, assigned_at, updated_at)
select ticket_id, client_id, ticket_type, agent_id, 'ASSIGNED', created_at, created_at
from assignments
where status = 'ASSIGNED';
