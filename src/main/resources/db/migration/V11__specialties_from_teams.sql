-- A team that handles a ticket type makes its members specialists in it. Specialties are no longer set per agent.
-- Specialties set before this change, that no team gives, get a team of their own so nobody loses one.
insert into teams (name)
select distinct t.name || ' specialists'
from agent_specialties s
join ticket_types t on t.code = s.ticket_type
where not exists (
    select 1 from team_agents ta join team_ticket_types tt on tt.team_id = ta.team_id
    where ta.agent_id = s.agent_id and tt.ticket_type = s.ticket_type)
  and not exists (select 1 from teams x where x.name = t.name || ' specialists');

insert into team_ticket_types (team_id, ticket_type)
select x.id, t.code from teams x join ticket_types t on x.name = t.name || ' specialists'
where not exists (select 1 from team_ticket_types y where y.team_id = x.id);

insert into team_agents (team_id, agent_id)
select x.id, s.agent_id
from agent_specialties s
join ticket_types t on t.code = s.ticket_type
join teams x on x.name = t.name || ' specialists'
where not exists (
    select 1 from team_agents ta join team_ticket_types tt on tt.team_id = ta.team_id
    where ta.agent_id = s.agent_id and tt.ticket_type = s.ticket_type)
on conflict do nothing;

drop table agent_specialties;

create view agent_specialties as
select distinct ta.agent_id, tt.ticket_type
from team_agents ta
join team_ticket_types tt on tt.team_id = ta.team_id;

-- Hibernate reads this like a table; deleting an agent may also clear their rows here. Change those into no-ops.
create rule agent_specialties_no_delete as on delete to agent_specialties do instead nothing;
create rule agent_specialties_no_insert as on insert to agent_specialties do instead nothing;
