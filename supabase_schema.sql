-- ============================================================================
-- MandiKhata — Sabji Mandi Wholesale & Supply Billing
-- Complete Supabase PostgreSQL Schema + Row Level Security (RLS) + Storage
-- Run this script once in your Supabase Dashboard -> SQL Editor.
-- ============================================================================

create extension if not exists "pgcrypto";

-- ----------------------------------------------------------------------------
-- 1. CUSTOMERS (Restaurants, Hotels, Canteens, Retailers)
-- ----------------------------------------------------------------------------
create table if not exists public.customers (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade default auth.uid(),
    name text not null check (char_length(trim(name)) > 0),
    phone text not null default '',
    photo_url text,
    address text not null default '',
    total_due numeric(12, 2) not null default 0,
    created_at timestamptz not null default now()
);

create index if not exists idx_customers_user_id on public.customers(user_id);
create index if not exists idx_customers_name on public.customers(user_id, name);

-- ----------------------------------------------------------------------------
-- 2. ITEMS (Master Sabji List & Daily Rates)
-- ----------------------------------------------------------------------------
create table if not exists public.items (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade default auth.uid(),
    name text not null check (char_length(trim(name)) > 0),
    default_rate numeric(10, 2) not null default 0 check (default_rate >= 0),
    unit text not null default 'Kg' check (unit in ('Kg', 'Gram', 'Piece', 'Crate', 'Dozen')),
    is_active boolean not null default true
);

create index if not exists idx_items_user_active on public.items(user_id, is_active);

-- ----------------------------------------------------------------------------
-- 3. BILLS (Daily Wholesale Supply Bills)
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
-- 4. BILL ITEMS (Line Items per Bill)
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
-- 5. TRANSACTIONS (Payment & Ledger History)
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

-- ============================================================================
-- ROW LEVEL SECURITY (RLS) — STRICT PER-WHOLESALER ISOLATION
-- ============================================================================
alter table public.customers enable row level security;
alter table public.items enable row level security;
alter table public.bills enable row level security;
alter table public.bill_items enable row level security;
alter table public.transactions enable row level security;

-- CUSTOMERS policies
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

-- ITEMS policies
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

-- BILLS policies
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

-- BILL ITEMS policies (scoped via parent bill ownership)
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

-- TRANSACTIONS policies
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
