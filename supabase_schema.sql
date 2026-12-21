-- ============================================================================
-- MandiKhata — Sabji Mandi Wholesale & Supply Billing + Online Order Module
-- Complete Supabase PostgreSQL Schema + Row Level Security (RLS) + Realtime
-- Run this script once (or re-run safely) in Supabase Dashboard -> SQL Editor.
-- ============================================================================

create extension if not exists "pgcrypto";

-- ----------------------------------------------------------------------------
-- 1. WHOLESALER SETTINGS (Global Online Order ON/OFF Toggle)
-- ----------------------------------------------------------------------------
create table if not exists public.wholesaler_settings (
    user_id uuid primary key references auth.users(id) on delete cascade default auth.uid(),
    online_order_enabled boolean not null default true,
    updated_at timestamptz not null default now()
);

-- ----------------------------------------------------------------------------
-- 2. CUSTOMERS (Restaurants, Hotels, Canteens, Retailers)
-- ----------------------------------------------------------------------------
create table if not exists public.customers (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade default auth.uid(),
    name text not null check (char_length(trim(name)) > 0),
    phone text not null default '',
    photo_url text,
    address text not null default '',
    total_due numeric(12, 2) not null default 0,
    online_order_enabled boolean not null default true,
    customer_auth_id uuid unique references auth.users(id) on delete set null,
    customer_login_id text unique,
    created_at timestamptz not null default now()
);

-- Safe migrations for existing installations
alter table public.customers add column if not exists online_order_enabled boolean not null default true;
alter table public.customers add column if not exists customer_auth_id uuid references auth.users(id) on delete set null;
alter table public.customers add column if not exists customer_login_id text;

do $$
begin
    if not exists (
        select 1 from pg_constraint where conname = 'customers_customer_auth_id_key'
    ) then
        alter table public.customers add constraint customers_customer_auth_id_key unique (customer_auth_id);
    end if;
    if not exists (
        select 1 from pg_constraint where conname = 'customers_customer_login_id_key'
    ) then
        alter table public.customers add constraint customers_customer_login_id_key unique (customer_login_id);
    end if;
end $$;

create index if not exists idx_customers_user_id on public.customers(user_id);
create index if not exists idx_customers_name on public.customers(user_id, name);
create index if not exists idx_customers_auth_id on public.customers(customer_auth_id);
create index if not exists idx_customers_login_id on public.customers(customer_login_id);

-- ----------------------------------------------------------------------------
-- 3. ITEMS (Master Sabji List & Daily Rates — Wholesaler ONLY)
-- ----------------------------------------------------------------------------
create table if not exists public.items (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade default auth.uid(),
    name text not null check (char_length(trim(name)) > 0),
    default_rate numeric(10, 2) not null default 0 check (default_rate >= 0),
    unit text not null default 'Kg' check (unit in ('Kg', 'Gram', 'Piece', 'Crate', 'Bora', 'Katta', 'Dozen')),
    image_url text,
    is_active boolean not null default true
);

alter table public.items add column if not exists image_url text;

-- Allow Bora & Katta units on existing installations
do $$
begin
    alter table public.items drop constraint if exists items_unit_check;
    alter table public.items add constraint items_unit_check
        check (unit in ('Kg', 'Gram', 'Piece', 'Crate', 'Bora', 'Katta', 'Dozen'));
exception when others then null;
end $$;

create index if not exists idx_items_user_active on public.items(user_id, is_active);

-- ----------------------------------------------------------------------------
-- 4. BILLS (Daily Wholesale Supply Bills)
-- ----------------------------------------------------------------------------
create table if not exists public.bills (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade default auth.uid(),
    customer_id uuid not null references public.customers(id) on delete cascade,
    bill_date date not null default current_date,
    previous_due numeric(12, 2) not null default 0,
    today_total numeric(12, 2) not null default 0 check (today_total >= 0),
    grand_total numeric(12, 2) not null default 0,
    paid_amount numeric(12, 2) not null default 0 check (paid_amount >= 0),
    closing_due numeric(12, 2) not null default 0,
    status text not null default 'UNPAID' check (status in ('PAID', 'PARTIAL', 'UNPAID')),
    created_at timestamptz not null default now()
);

create index if not exists idx_bills_user_date on public.bills(user_id, bill_date desc);
create index if not exists idx_bills_customer on public.bills(customer_id, created_at desc);

-- ----------------------------------------------------------------------------
-- 5. BILL ITEMS (Line Items per Bill)
-- ----------------------------------------------------------------------------
create table if not exists public.bill_items (
    id uuid primary key default gen_random_uuid(),
    bill_id uuid not null references public.bills(id) on delete cascade,
    item_name text not null check (char_length(trim(item_name)) > 0),
    quantity numeric(10, 3) not null check (quantity > 0),
    unit text not null default 'Kg',
    rate numeric(10, 2) not null check (rate >= 0),
    total_price numeric(12, 2) not null check (total_price >= 0)
);

create index if not exists idx_bill_items_bill_id on public.bill_items(bill_id);

-- ----------------------------------------------------------------------------
-- 6. TRANSACTIONS (Payment & Ledger History)
-- ----------------------------------------------------------------------------
create table if not exists public.transactions (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade default auth.uid(),
    customer_id uuid not null references public.customers(id) on delete cascade,
    bill_id uuid references public.bills(id) on delete set null,
    type text not null check (type in ('BILL', 'PAYMENT')),
    amount numeric(12, 2) not null check (amount >= 0),
    payment_mode text not null default 'Cash' check (
        payment_mode in ('Cash', 'UPI / GPay / PhonePe', 'Bank Transfer', 'Bill')
    ),
    notes text not null default '',
    transaction_date timestamptz not null default now()
);

create index if not exists idx_transactions_user_date on public.transactions(user_id, transaction_date desc);
create index if not exists idx_transactions_customer on public.transactions(customer_id, transaction_date desc);

-- ----------------------------------------------------------------------------
-- 7. ONLINE ORDERS (NO prices / rates exposed anywhere in these tables!)
-- ----------------------------------------------------------------------------
create table if not exists public.online_orders (
    id uuid primary key default gen_random_uuid(),
    wholesaler_id uuid not null references auth.users(id) on delete cascade,
    customer_id uuid not null references public.customers(id) on delete cascade,
    bill_id uuid references public.bills(id) on delete set null,
    status text not null default 'NEW' check (status in ('NEW', 'ACCEPTED', 'REJECTED', 'BILLED')),
    notes text,
    created_at timestamptz not null default now()
);

alter table public.online_orders add column if not exists bill_id uuid references public.bills(id) on delete set null;

create index if not exists idx_online_orders_wholesaler on public.online_orders(wholesaler_id, created_at desc);
create index if not exists idx_online_orders_customer on public.online_orders(customer_id, created_at desc);
create index if not exists idx_online_orders_status on public.online_orders(wholesaler_id, status, created_at desc);

create table if not exists public.online_order_items (
    id uuid primary key default gen_random_uuid(),
    order_id uuid not null references public.online_orders(id) on delete cascade,
    item_id uuid references public.items(id) on delete set null,
    item_name text not null check (char_length(trim(item_name)) > 0),
    quantity numeric(10, 3) not null check (quantity > 0),
    unit text not null default 'Kg'
);

create index if not exists idx_online_order_items_order_id on public.online_order_items(order_id);

-- ============================================================================
-- SECURE CUSTOMER PORTAL RPCs (STRICT ZERO-PRICE ACCESS FOR CUSTOMERS)
-- Customers NEVER read public.items (which holds rates) or public.customers
-- (which holds total_due). They only call these narrowly scoped functions.
-- ============================================================================

create or replace function public.get_customer_portal_status()
returns table (
    customer_id uuid,
    wholesaler_id uuid,
    customer_name text,
    customer_phone text,
    customer_photo_url text,
    customer_login_id text,
    customer_online_order_enabled boolean,
    wholesaler_online_order_enabled boolean
)
language sql
security definer
set search_path = public
stable
as $$
    select
        c.id as customer_id,
        c.user_id as wholesaler_id,
        c.name as customer_name,
        c.phone as customer_phone,
        c.photo_url as customer_photo_url,
        c.customer_login_id,
        c.online_order_enabled as customer_online_order_enabled,
        coalesce(ws.online_order_enabled, true) as wholesaler_online_order_enabled
    from public.customers c
    left join public.wholesaler_settings ws on ws.user_id = c.user_id
    where c.customer_auth_id = auth.uid()
    limit 1;
$$;

revoke all on function public.get_customer_portal_status() from public;
grant execute on function public.get_customer_portal_status() to authenticated;

-- Zero-price vegetable catalog for the logged-in customer (now includes image_url, STILL NO RATES!)
drop function if exists public.get_customer_catalog();
create or replace function public.get_customer_catalog()
returns table (
    id uuid,
    name text,
    unit text,
    image_url text
)
language sql
security definer
set search_path = public
stable
as $$
    select
        i.id,
        i.name,
        i.unit,
        i.image_url
    from public.items i
    inner join public.customers c on c.user_id = i.user_id
    where c.customer_auth_id = auth.uid()
      and i.is_active = true
    order by i.name asc;
$$;

revoke all on function public.get_customer_catalog() from public;
grant execute on function public.get_customer_catalog() to authenticated;

-- Strict BILLED-only bill summary RPC for logged-in customer.
-- Returns bill details & rates ONLY when order belongs to auth.uid() AND status = 'BILLED'.
create or replace function public.get_customer_bill_details(p_order_id uuid)
returns jsonb
language plpgsql
security definer
set search_path = public
stable
as $$
declare
    v_result jsonb;
begin
    select jsonb_build_object(
        'bill_id', b.id,
        'bill_date', b.bill_date,
        'customer_name', c.name,
        'customer_phone', c.phone,
        'aaj_ka_bill', b.today_total,
        'kal_ka_due', b.previous_due,
        'total_hisab', b.grand_total,
        'paid_amount', b.paid_amount,
        'closing_due', b.closing_due,
        'status', b.status,
        'notes', coalesce(o.notes, ''),
        'payment_mode', coalesce(
            (select t.payment_mode from public.transactions t
              where t.bill_id = b.id and t.type = 'PAYMENT'
              order by t.transaction_date desc limit 1),
            'Cash'
        ),
        'items', coalesce(
            (select jsonb_agg(
                jsonb_build_object(
                    'item_name', bi.item_name,
                    'quantity', bi.quantity,
                    'unit', bi.unit,
                    'rate', bi.rate,
                    'total_price', bi.total_price
                )
            ) from public.bill_items bi where bi.bill_id = b.id),
            '[]'::jsonb
        )
    )
    into v_result
    from public.online_orders o
    inner join public.customers c on c.id = o.customer_id
    inner join public.bills b on b.id = o.bill_id
    where o.id = p_order_id
      and c.customer_auth_id = auth.uid()
      and o.status = 'BILLED'
      and o.bill_id is not null
    limit 1;

    if v_result is null then
        raise exception 'Bill abhi ready nahi hua hai ya access nahi hai.';
    end if;

    return v_result;
end;
$$;

revoke all on function public.get_customer_bill_details(uuid) from public;
grant execute on function public.get_customer_bill_details(uuid) to authenticated;

-- Atomic order placement helper (validates ON/OFF flags & forces status='NEW')
create or replace function public.place_customer_online_order(
    p_notes text default null,
    p_items jsonb default '[]'::jsonb
)
returns uuid
language plpgsql
security definer
set search_path = public
as $$
declare
    v_customer record;
    v_wholesaler_enabled boolean;
    v_order_id uuid;
    v_item jsonb;
    v_item_count integer := 0;
begin
    select c.id, c.user_id, c.online_order_enabled
      into v_customer
      from public.customers c
     where c.customer_auth_id = auth.uid()
     limit 1;

    if not found then
        raise exception 'Customer account not linked to any wholesaler';
    end if;

    select coalesce(ws.online_order_enabled, true)
      into v_wholesaler_enabled
      from public.wholesaler_settings ws
     where ws.user_id = v_customer.user_id;

    if coalesce(v_wholesaler_enabled, true) = false or v_customer.online_order_enabled = false then
        raise exception 'Abhi Online Order band hai, baad mein try karein.';
    end if;

    if p_items is null or jsonb_typeof(p_items) <> 'array' or jsonb_array_length(p_items) = 0 then
        raise exception 'Kam se kam ek sabji item chunein.';
    end if;

    insert into public.online_orders (wholesaler_id, customer_id, status, notes)
    values (
        v_customer.user_id,
        v_customer.id,
        'NEW',
        nullif(trim(coalesce(p_notes, '')), '')
    )
    returning id into v_order_id;

    for v_item in select * from jsonb_array_elements(p_items)
    loop
        if coalesce((v_item->>'quantity')::numeric, 0) > 0
           and char_length(trim(coalesce(v_item->>'item_name', ''))) > 0 then
            insert into public.online_order_items (order_id, item_id, item_name, quantity, unit)
            values (
                v_order_id,
                nullif(trim(coalesce(v_item->>'item_id', '')), '')::uuid,
                trim(v_item->>'item_name'),
                (v_item->>'quantity')::numeric,
                coalesce(nullif(trim(v_item->>'unit'), ''), 'Kg')
            );
            v_item_count := v_item_count + 1;
        end if;
    end loop;

    if v_item_count = 0 then
        raise exception 'Kam se kam ek valid sabji item chunein.';
    end if;

    return v_order_id;
end;
$$;

revoke all on function public.place_customer_online_order(text, jsonb) from public;
grant execute on function public.place_customer_online_order(text, jsonb) to authenticated;

-- ============================================================================
-- ROW LEVEL SECURITY (RLS) — STRICT WHOLESALER & CUSTOMER ISOLATION
-- ============================================================================
alter table public.wholesaler_settings enable row level security;
alter table public.customers enable row level security;
alter table public.items enable row level security;
alter table public.bills enable row level security;
alter table public.bill_items enable row level security;
alter table public.transactions enable row level security;
alter table public.online_orders enable row level security;
alter table public.online_order_items enable row level security;

-- WHOLESALER SETTINGS policies
drop policy if exists "Wholesaler reads own settings" on public.wholesaler_settings;
create policy "Wholesaler reads own settings"
    on public.wholesaler_settings for select
    using (auth.uid() = user_id);

drop policy if exists "Wholesaler inserts own settings" on public.wholesaler_settings;
create policy "Wholesaler inserts own settings"
    on public.wholesaler_settings for insert
    with check (auth.uid() = user_id);

drop policy if exists "Wholesaler updates own settings" on public.wholesaler_settings;
create policy "Wholesaler updates own settings"
    on public.wholesaler_settings for update
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);

-- CUSTOMERS policies (wholesaler only — customers use get_customer_portal_status() RPC)
drop policy if exists "Wholesaler reads own customers" on public.customers;
create policy "Wholesaler reads own customers"
    on public.customers for select
    using (auth.uid() = user_id);

drop policy if exists "Wholesaler inserts own customers" on public.customers;
create policy "Wholesaler inserts own customers"
    on public.customers for insert
    with check (auth.uid() = user_id);

drop policy if exists "Wholesaler updates own customers" on public.customers;
create policy "Wholesaler updates own customers"
    on public.customers for update
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);

drop policy if exists "Wholesaler deletes own customers" on public.customers;
create policy "Wholesaler deletes own customers"
    on public.customers for delete
    using (auth.uid() = user_id);

-- ITEMS policies (wholesaler only — customers use get_customer_catalog() with NO rates!)
drop policy if exists "Wholesaler reads own items" on public.items;
create policy "Wholesaler reads own items"
    on public.items for select
    using (auth.uid() = user_id);

drop policy if exists "Wholesaler inserts own items" on public.items;
create policy "Wholesaler inserts own items"
    on public.items for insert
    with check (auth.uid() = user_id);

drop policy if exists "Wholesaler updates own items" on public.items;
create policy "Wholesaler updates own items"
    on public.items for update
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);

drop policy if exists "Wholesaler deletes own items" on public.items;
create policy "Wholesaler deletes own items"
    on public.items for delete
    using (auth.uid() = user_id);

-- BILLS policies (wholesaler only)
drop policy if exists "Wholesaler reads own bills" on public.bills;
create policy "Wholesaler reads own bills"
    on public.bills for select
    using (auth.uid() = user_id);

drop policy if exists "Wholesaler inserts own bills" on public.bills;
create policy "Wholesaler inserts own bills"
    on public.bills for insert
    with check (
        auth.uid() = user_id
        and exists (
            select 1 from public.customers c
            where c.id = customer_id and c.user_id = auth.uid()
        )
    );

drop policy if exists "Wholesaler updates own bills" on public.bills;
create policy "Wholesaler updates own bills"
    on public.bills for update
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);

drop policy if exists "Wholesaler deletes own bills" on public.bills;
create policy "Wholesaler deletes own bills"
    on public.bills for delete
    using (auth.uid() = user_id);

-- BILL ITEMS policies (wholesaler only)
drop policy if exists "Wholesaler reads own bill_items" on public.bill_items;
create policy "Wholesaler reads own bill_items"
    on public.bill_items for select
    using (
        exists (
            select 1 from public.bills b
            where b.id = bill_items.bill_id and b.user_id = auth.uid()
        )
    );

drop policy if exists "Wholesaler inserts own bill_items" on public.bill_items;
create policy "Wholesaler inserts own bill_items"
    on public.bill_items for insert
    with check (
        exists (
            select 1 from public.bills b
            where b.id = bill_items.bill_id and b.user_id = auth.uid()
        )
    );

drop policy if exists "Wholesaler updates own bill_items" on public.bill_items;
create policy "Wholesaler updates own bill_items"
    on public.bill_items for update
    using (
        exists (
            select 1 from public.bills b
            where b.id = bill_items.bill_id and b.user_id = auth.uid()
        )
    );

drop policy if exists "Wholesaler deletes own bill_items" on public.bill_items;
create policy "Wholesaler deletes own bill_items"
    on public.bill_items for delete
    using (
        exists (
            select 1 from public.bills b
            where b.id = bill_items.bill_id and b.user_id = auth.uid()
        )
    );

-- TRANSACTIONS policies (wholesaler only)
drop policy if exists "Wholesaler reads own transactions" on public.transactions;
create policy "Wholesaler reads own transactions"
    on public.transactions for select
    using (auth.uid() = user_id);

drop policy if exists "Wholesaler inserts own transactions" on public.transactions;
create policy "Wholesaler inserts own transactions"
    on public.transactions for insert
    with check (
        auth.uid() = user_id
        and exists (
            select 1 from public.customers c
            where c.id = customer_id and c.user_id = auth.uid()
        )
    );

drop policy if exists "Wholesaler deletes own transactions" on public.transactions;
create policy "Wholesaler deletes own transactions"
    on public.transactions for delete
    using (auth.uid() = user_id);

-- Helper functions (SECURITY DEFINER) so customer RLS policies on
-- online_orders / online_order_items can verify ownership without granting
-- customers SELECT access to public.customers (total_due) or wholesaler_settings.
create or replace function public.is_linked_customer(p_customer_id uuid)
returns boolean
language sql
security definer
set search_path = public
stable
as $$
    select exists (
        select 1 from public.customers c
        where c.id = p_customer_id
          and c.customer_auth_id = auth.uid()
    );
$$;

revoke all on function public.is_linked_customer(uuid) from public;
grant execute on function public.is_linked_customer(uuid) to authenticated;

create or replace function public.can_customer_place_order(p_customer_id uuid, p_wholesaler_id uuid)
returns boolean
language sql
security definer
set search_path = public
stable
as $$
    select exists (
        select 1 from public.customers c
        left join public.wholesaler_settings ws on ws.user_id = c.user_id
        where c.id = p_customer_id
          and c.user_id = p_wholesaler_id
          and c.customer_auth_id = auth.uid()
          and c.online_order_enabled = true
          and coalesce(ws.online_order_enabled, true) = true
    );
$$;

revoke all on function public.can_customer_place_order(uuid, uuid) from public;
grant execute on function public.can_customer_place_order(uuid, uuid) to authenticated;

-- ONLINE ORDERS policies (wholesaler full manage, customer own read + NEW insert only)
drop policy if exists "Wholesaler reads own online_orders" on public.online_orders;
create policy "Wholesaler reads own online_orders"
    on public.online_orders for select
    using (auth.uid() = wholesaler_id);

drop policy if exists "Customer reads own online_orders" on public.online_orders;
create policy "Customer reads own online_orders"
    on public.online_orders for select
    using (public.is_linked_customer(online_orders.customer_id));

drop policy if exists "Customer inserts own NEW online_orders" on public.online_orders;
create policy "Customer inserts own NEW online_orders"
    on public.online_orders for insert
    with check (
        status = 'NEW'
        and public.can_customer_place_order(online_orders.customer_id, online_orders.wholesaler_id)
    );

drop policy if exists "Wholesaler updates own online_orders" on public.online_orders;
create policy "Wholesaler updates own online_orders"
    on public.online_orders for update
    using (auth.uid() = wholesaler_id)
    with check (auth.uid() = wholesaler_id);

drop policy if exists "Wholesaler deletes own online_orders" on public.online_orders;
create policy "Wholesaler deletes own online_orders"
    on public.online_orders for delete
    using (auth.uid() = wholesaler_id);

-- ONLINE ORDER ITEMS policies (NO price columns exist anywhere!)
drop policy if exists "Wholesaler reads own online_order_items" on public.online_order_items;
create policy "Wholesaler reads own online_order_items"
    on public.online_order_items for select
    using (
        exists (
            select 1 from public.online_orders o
            where o.id = online_order_items.order_id
              and o.wholesaler_id = auth.uid()
        )
    );

drop policy if exists "Customer reads own online_order_items" on public.online_order_items;
create policy "Customer reads own online_order_items"
    on public.online_order_items for select
    using (
        exists (
            select 1 from public.online_orders o
            where o.id = online_order_items.order_id
              and public.is_linked_customer(o.customer_id)
        )
    );

drop policy if exists "Customer inserts own online_order_items" on public.online_order_items;
create policy "Customer inserts own online_order_items"
    on public.online_order_items for insert
    with check (
        exists (
            select 1 from public.online_orders o
            where o.id = online_order_items.order_id
              and o.status = 'NEW'
              and public.is_linked_customer(o.customer_id)
        )
    );

-- ============================================================================
-- SUPABASE REALTIME — INSTANT ZOMATO-STYLE ORDER ALERTS
-- ============================================================================
do $$
begin
    if not exists (
        select 1
        from pg_publication_tables
        where pubname = 'supabase_realtime'
          and schemaname = 'public'
          and tablename = 'online_orders'
    ) then
        alter publication supabase_realtime add table public.online_orders;
    end if;
exception when others then
    null;
end $$;

-- ============================================================================
-- SUPABASE STORAGE BUCKET FOR CUSTOMER / RESTAURANT PHOTOS
-- ============================================================================
insert into storage.buckets (id, name, public)
values ('customer-photos', 'customer-photos', true)
on conflict (id) do nothing;

drop policy if exists "Wholesaler uploads own customer photos" on storage.objects;
create policy "Wholesaler uploads own customer photos"
    on storage.objects for insert to authenticated
    with check (
        bucket_id = 'customer-photos'
        and (storage.foldername(name))[1] = auth.uid()::text
    );

drop policy if exists "Wholesaler updates own customer photos" on storage.objects;
create policy "Wholesaler updates own customer photos"
    on storage.objects for update to authenticated
    using (
        bucket_id = 'customer-photos'
        and (storage.foldername(name))[1] = auth.uid()::text
    );

drop policy if exists "Wholesaler deletes own customer photos" on storage.objects;
create policy "Wholesaler deletes own customer photos"
    on storage.objects for delete to authenticated
    using (
        bucket_id = 'customer-photos'
        and (storage.foldername(name))[1] = auth.uid()::text
    );

drop policy if exists "Public reads customer photos" on storage.objects;
create policy "Public reads customer photos"
    on storage.objects for select
    using (bucket_id = 'customer-photos');

-- ============================================================================
-- APP VERSION CHECK / IN-APP UPDATE CONFIG (PUBLIC READ-ONLY)
-- ============================================================================
create table if not exists public.app_config (
    id text primary key default 'android',
    latest_version_code integer not null default 1,
    latest_version_name text not null default '1.0.0',
    min_supported_version_code integer not null default 1,
    apk_download_url text not null default '',
    release_notes text default 'Naye features aur bug fixes',
    force_update boolean not null default false,
    updated_at timestamptz not null default now()
);

alter table public.app_config enable row level security;

drop policy if exists "Anyone can read app_config" on public.app_config;
create policy "Anyone can read app_config"
    on public.app_config for select
    using (true);

insert into public.app_config (id, latest_version_code, latest_version_name, min_supported_version_code, apk_download_url, release_notes, force_update)
values ('android', 1, '1.0', 1, '', 'Naye features aur bug fixes', false)
on conflict (id) do nothing;

-- ============================================================================
-- SUPABASE STORAGE BUCKET FOR VEGETABLE ITEM IMAGES
-- ============================================================================
insert into storage.buckets (id, name, public)
values ('item-images', 'item-images', true)
on conflict (id) do nothing;

drop policy if exists "Wholesaler uploads own item images" on storage.objects;
create policy "Wholesaler uploads own item images"
    on storage.objects for insert to authenticated
    with check (
        bucket_id = 'item-images'
        and (storage.foldername(name))[1] = auth.uid()::text
    );

drop policy if exists "Wholesaler updates own item images" on storage.objects;
create policy "Wholesaler updates own item images"
    on storage.objects for update to authenticated
    using (
        bucket_id = 'item-images'
        and (storage.foldername(name))[1] = auth.uid()::text
    );

drop policy if exists "Wholesaler deletes own item images" on storage.objects;
create policy "Wholesaler deletes own item images"
    on storage.objects for delete to authenticated
    using (
        bucket_id = 'item-images'
        and (storage.foldername(name))[1] = auth.uid()::text
    );

drop policy if exists "Public reads item images" on storage.objects;
create policy "Public reads item images"
    on storage.objects for select
    using (bucket_id = 'item-images');

-- Reload PostgREST schema cache so new tables/columns/RPCs work immediately
notify pgrst, 'reload schema';
