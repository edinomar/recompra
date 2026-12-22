create table clients (
  id    varchar(36) primary key,
  name  varchar(120) not null,
  phone varchar(30),
  cpf   varchar(20),
  notes varchar(255)
);

create table medications (
  id               varchar(36) primary key,
  client_id        varchar(36) references clients(id) on delete set null,
  name             varchar(120) not null,
  dose             varchar(60),
  per_day          double precision not null default 1,
  box_qty          integer not null default 1,
  stock            double precision not null default 0,
  stock_date       date not null,
  alert_days       integer not null default 7,
  price            double precision not null default 0,
  last_notified_on date
);

create index idx_medications_client on medications(client_id);
