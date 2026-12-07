create table label (
    id         bigserial primary key,
    name       text not null,
    color      text not null,
    sort_order int  not null default 0
);
insert into label (name, color, sort_order) values
    ('Trường',    '#2563EB', 1),
    ('Dạy thêm',  '#16A34A', 2),
    ('Tiệm sách', '#D97706', 3);

create table series (
    id             bigserial primary key,
    title          text  not null,
    weekdays       int[] not null,
    start_date     date  not null,
    end_date       date,
    start_time     time,
    end_time       time,
    label_id       bigint references label (id) on delete set null,
    remind_minutes int,
    note           text
);

create table task (
    id              bigserial primary key,
    title           text        not null,
    date            date        not null,
    start_time      time,
    end_time        time,
    label_id        bigint references label (id) on delete set null,
    is_deadline     boolean     not null default false,
    remind_minutes  int,
    note            text,
    done_at         timestamptz,
    series_id       bigint references series (id) on delete cascade,
    occurrence_date date,
    cancelled       boolean     not null default false,
    created_at      timestamptz not null default now(),
    unique (series_id, occurrence_date)
);
create index task_date_idx on task (date);

create table day_note (
    date    date primary key,
    content text not null
);

create table app_settings (
    id           int primary key check (id = 1),
    morning_time time not null default '06:30'
);
insert into app_settings (id) values (1);

create table push_subscription (
    endpoint text primary key,
    p256dh   text not null,
    auth     text not null
);

create table sent_notification (
    key     text primary key,
    sent_at timestamptz not null
);

create table login_token (
    token_hash text primary key,
    created_at timestamptz not null
);
