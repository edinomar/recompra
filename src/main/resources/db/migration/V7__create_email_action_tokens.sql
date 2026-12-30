create table email_action_tokens (
  id varchar(36) primary key,
  user_id varchar(36) not null references app_users(id) on delete cascade,
  purpose varchar(24) not null,
  token_hash varchar(64) not null unique,
  expires_at timestamp with time zone not null,
  created_at timestamp with time zone not null default current_timestamp,
  constraint ck_email_action_tokens_purpose check (purpose in ('VERIFY_EMAIL', 'RESET_PASSWORD'))
);

create index idx_email_action_tokens_user_purpose on email_action_tokens(user_id, purpose);
create index idx_email_action_tokens_expiry on email_action_tokens(expires_at);
