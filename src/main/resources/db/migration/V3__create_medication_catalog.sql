create table medication_catalog (
  id      varchar(36) primary key,
  name    varchar(120) not null,
  dose    varchar(60),
  box_qty integer not null default 1,
  price   double precision not null default 0
);

insert into medication_catalog (id, name, dose, box_qty, price)
select id, name, dose, box_qty, price
from medications;

alter table medications add column catalog_item_id varchar(36);

update medications
set catalog_item_id = id;

alter table medications
  add constraint fk_medications_catalog
  foreign key (catalog_item_id) references medication_catalog(id) on delete set null;
