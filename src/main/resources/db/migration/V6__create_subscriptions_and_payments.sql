create table billing_subscriptions (
  id varchar(36) primary key,
  pharmacy_id varchar(36) not null references pharmacies(id),
  plan_id varchar(36) not null references billing_plans(id),
  billing_period varchar(16) not null,
  status varchar(24) not null,
  payer_email varchar(254) not null,
  external_reference varchar(100) not null unique,
  provider_subscription_id varchar(100) unique,
  checkout_url text,
  amount numeric(12,2) not null,
  trial_ends_at timestamp with time zone,
  current_period_ends_at timestamp with time zone,
  next_payment_at timestamp with time zone,
  canceled_at timestamp with time zone,
  created_at timestamp with time zone not null default current_timestamp,
  updated_at timestamp with time zone not null default current_timestamp,
  constraint ck_billing_subscriptions_period check (billing_period in ('MONTHLY', 'ANNUAL')),
  constraint ck_billing_subscriptions_status check (status in ('PENDING', 'TRIAL', 'ACTIVE', 'OVERDUE', 'CANCELED', 'SUSPENDED')),
  constraint ck_billing_subscriptions_amount check (amount >= 0)
);

create unique index uq_billing_subscription_one_current_per_pharmacy
  on billing_subscriptions(pharmacy_id)
  where status in ('PENDING', 'TRIAL', 'ACTIVE', 'OVERDUE', 'SUSPENDED');
create index idx_billing_subscriptions_status_next_payment on billing_subscriptions(status, next_payment_at);
create index idx_billing_subscriptions_pharmacy_created on billing_subscriptions(pharmacy_id, created_at desc);

create table billing_payments (
  id varchar(36) primary key,
  subscription_id varchar(36) not null references billing_subscriptions(id),
  provider_payment_id varchar(100) unique,
  status varchar(24) not null,
  amount numeric(12,2) not null,
  fee_amount numeric(12,2),
  net_amount numeric(12,2),
  approved_at timestamp with time zone,
  provider_status varchar(60),
  created_at timestamp with time zone not null default current_timestamp,
  updated_at timestamp with time zone not null default current_timestamp
);
create index idx_billing_payments_subscription_created on billing_payments(subscription_id, created_at desc);
create index idx_billing_payments_status_created on billing_payments(status, created_at desc);

create table billing_webhook_events (
  id varchar(36) primary key,
  provider_event_id varchar(180) not null unique,
  event_type varchar(80) not null,
  resource_id varchar(100),
  payload text not null,
  processing_status varchar(20) not null default 'RECEIVED',
  attempts integer not null default 0,
  last_error varchar(1000),
  received_at timestamp with time zone not null default current_timestamp,
  processed_at timestamp with time zone,
  constraint ck_billing_webhook_processing check (processing_status in ('RECEIVED', 'PROCESSED', 'FAILED', 'IGNORED'))
);
create index idx_billing_webhook_events_retry on billing_webhook_events(processing_status, received_at);

create table billing_subscription_history (
  id varchar(36) primary key,
  subscription_id varchar(36) not null references billing_subscriptions(id),
  old_status varchar(24),
  new_status varchar(24) not null,
  note varchar(500),
  occurred_at timestamp with time zone not null default current_timestamp
);
create index idx_billing_subscription_history_subscription on billing_subscription_history(subscription_id, occurred_at desc);
