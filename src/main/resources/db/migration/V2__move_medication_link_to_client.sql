create table client_medications (
  client_id     varchar(36) not null references clients(id) on delete cascade,
  medication_id varchar(36) not null unique references medications(id) on delete cascade,
  primary key (client_id, medication_id)
);

insert into client_medications (client_id, medication_id)
select client_id, id
from medications
where client_id is not null;

drop index if exists idx_medications_client;

alter table medications drop column client_id;
