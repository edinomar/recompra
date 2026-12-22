create table pharmacies (
  id varchar(36) primary key,
  name varchar(160) not null,
  created_at timestamp with time zone not null default current_timestamp
);

insert into pharmacies (id, name) values ('legacy-redenova', 'Drogarias RedeNova');

create table app_users (
  id varchar(36) primary key,
  email varchar(254) not null,
  full_name varchar(120) not null,
  password_hash varchar(100) not null,
  role varchar(32) not null,
  pharmacy_id varchar(36) references pharmacies(id),
  enabled boolean not null default true,
  created_at timestamp with time zone not null default current_timestamp,
  constraint uq_app_users_email unique (email),
  constraint ck_app_users_role check (role in ('SYSTEM_ADMIN', 'PHARMACY_ADMIN', 'PHARMACY_USER')),
  constraint ck_app_users_pharmacy check ((role = 'SYSTEM_ADMIN' and pharmacy_id is null) or (role <> 'SYSTEM_ADMIN' and pharmacy_id is not null))
);

alter table clients add column pharmacy_id varchar(36);
alter table medication_catalog add column pharmacy_id varchar(36);
alter table medications add column pharmacy_id varchar(36);

update clients set pharmacy_id = 'legacy-redenova';
update medication_catalog set pharmacy_id = 'legacy-redenova';
update medications set pharmacy_id = 'legacy-redenova';

alter table clients alter column pharmacy_id set not null;
alter table medication_catalog alter column pharmacy_id set not null;
alter table medications alter column pharmacy_id set not null;

alter table clients add constraint fk_clients_pharmacy foreign key (pharmacy_id) references pharmacies(id);
alter table medication_catalog add constraint fk_medication_catalog_pharmacy foreign key (pharmacy_id) references pharmacies(id);
alter table medications add constraint fk_medications_pharmacy foreign key (pharmacy_id) references pharmacies(id);

create index idx_clients_pharmacy_name on clients(pharmacy_id, name);
create index idx_medication_catalog_pharmacy_name on medication_catalog(pharmacy_id, name);
create index idx_medications_pharmacy_name on medications(pharmacy_id, name);
create index idx_app_users_pharmacy on app_users(pharmacy_id);
