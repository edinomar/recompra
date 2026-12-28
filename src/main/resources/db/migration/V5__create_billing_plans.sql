create table billing_plans (
  id varchar(36) primary key,
  name varchar(120) not null,
  description varchar(1000),
  category varchar(60) not null default 'STANDARD',
  monthly_price numeric(12,2) not null,
  annual_price numeric(12,2),
  max_users integer,
  max_clients integer,
  features_json text not null default '[]',
  trial_days integer not null default 0,
  active boolean not null default true,
  created_at timestamp with time zone not null default current_timestamp,
  updated_at timestamp with time zone not null default current_timestamp,
  constraint ck_billing_plans_monthly_price check (monthly_price >= 0),
  constraint ck_billing_plans_annual_price check (annual_price is null or annual_price >= 0),
  constraint ck_billing_plans_limits check ((max_users is null or max_users > 0) and (max_clients is null or max_clients > 0)),
  constraint ck_billing_plans_trial_days check (trial_days >= 0)
);

create index idx_billing_plans_active_name on billing_plans(active, name);
