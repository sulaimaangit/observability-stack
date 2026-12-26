create table stock (
    sku       varchar(40) primary key,
    available integer not null check (available >= 0)
);

-- Large quantities so a load test does not run out. SOLD-OUT always answers 409.
insert into stock (sku, available) values
    ('KEYBOARD', 10000000),
    ('MOUSE',    10000000),
    ('MONITOR',  10000000),
    ('SOLD-OUT', 0);
