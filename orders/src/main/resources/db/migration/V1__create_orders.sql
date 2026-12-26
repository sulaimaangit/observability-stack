create table orders (
    id         uuid primary key,
    sku        varchar(40) not null,
    quantity   integer     not null check (quantity > 0),
    status     varchar(20) not null check (status in ('PENDING', 'CONFIRMED', 'REJECTED', 'FAILED')),
    created_at timestamptz not null
);
