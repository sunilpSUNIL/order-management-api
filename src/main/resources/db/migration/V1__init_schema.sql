create table app_user (
    id            bigserial primary key,
    username      varchar(50)  not null unique,
    password_hash varchar(100) not null,
    role          varchar(20)  not null
);

create table orders (
    id                bigserial primary key,
    customer_username varchar(50)    not null,
    status            varchar(20)    not null,
    total_amount      numeric(12, 2) not null,
    created_at        timestamptz    not null,
    updated_at        timestamptz    not null,
    version           bigint         not null default 0
);
create index idx_orders_customer_username on orders (customer_username);
create index idx_orders_status on orders (status);

create table order_item (
    id           bigserial primary key,
    order_id     bigint         not null references orders (id) on delete cascade,
    sku          varchar(64)    not null,
    product_name varchar(200)   not null,
    quantity     integer        not null check (quantity > 0),
    unit_price   numeric(12, 2) not null check (unit_price > 0)
);
create index idx_order_item_order_id on order_item (order_id);

create table shipment (
    id              bigserial primary key,
    order_id        bigint       not null unique references orders (id),
    carrier         varchar(50)  not null,
    tracking_number varchar(100) not null,
    created_at      timestamptz  not null
);

create table shipment_event (
    id          bigserial primary key,
    shipment_id bigint       not null references shipment (id) on delete cascade,
    status      varchar(30)  not null,
    location    varchar(200),
    description varchar(500),
    occurred_at timestamptz  not null
);
create index idx_shipment_event_shipment_id on shipment_event (shipment_id);
