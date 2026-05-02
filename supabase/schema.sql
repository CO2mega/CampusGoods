-- ============================================================
-- CampusGoods Supabase Schema (idempotent — safe to re-run)
-- Run this in Supabase SQL Editor
-- ============================================================

-- Enable UUID extension
create extension if not exists "uuid-ossp";

-- ============================================================
-- PROFILES (extends auth.users)
-- ============================================================
create table if not exists public.profiles (
    id uuid references auth.users(id) on delete cascade primary key,
    nickname text not null default '',
    avatar_url text,
    created_at timestamptz not null default now()
);

alter table public.profiles enable row level security;

drop policy if exists "profiles_select_all" on public.profiles;
create policy "profiles_select_all" on public.profiles
    for select using (true);

drop policy if exists "profiles_update_own" on public.profiles;
create policy "profiles_update_own" on public.profiles
    for update using (auth.uid() = id);

drop policy if exists "profiles_insert_own" on public.profiles;
create policy "profiles_insert_own" on public.profiles
    for insert with check (auth.uid() = id);

-- Auto-create profile on signup (deferred for unverified email accounts)
create or replace function public.handle_new_user()
returns trigger language plpgsql security definer set search_path = public as $$
declare
    v_nickname text;
begin
    if new.email_confirmed_at is null
       and coalesce(new.raw_app_meta_data->>'provider', 'email') = 'email' then
        return new;
    end if;
    v_nickname := coalesce(
        nullif(trim(new.raw_user_meta_data->>'nickname'), ''),
        split_part(new.email, '@', 1)
    );
    begin
        insert into public.profiles (id, nickname)
        values (new.id, v_nickname)
        on conflict (id) do nothing;
    exception when others then
        raise exception 'operation_failed' using errcode = 'P0001';
    end;
    return new;
end;
$$;

-- Create profile when user confirms their email
create or replace function public.handle_email_confirmed()
returns trigger language plpgsql security definer set search_path = public as $$
declare
    v_nickname text;
begin
    if old.email_confirmed_at is null and new.email_confirmed_at is not null then
        v_nickname := coalesce(
            nullif(trim(new.raw_user_meta_data->>'nickname'), ''),
            split_part(new.email, '@', 1)
        );
        begin
            insert into public.profiles (id, nickname)
            values (new.id, v_nickname)
            on conflict (id) do nothing;
        exception when others then
            raise exception 'operation_failed' using errcode = 'P0001';
        end;
    end if;
    return new;
end;
$$;

drop trigger if exists on_auth_user_email_confirmed on auth.users;
create trigger on_auth_user_email_confirmed
    after update on auth.users
    for each row execute procedure public.handle_email_confirmed();

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
    after insert on auth.users
    for each row execute procedure public.handle_new_user();

-- ============================================================
-- ITEMS
-- ============================================================
create table if not exists public.items (
    id uuid primary key default uuid_generate_v4(),
    seller_id uuid not null references public.profiles(id) on delete cascade,
    title text not null,
    description text not null default '',
    price numeric(10,2) not null default 0,
    category text not null default '',
    tags text[] not null default '{}',
    images text[] not null default '{}',
    status text not null default 'active' check (status in ('active', 'sold', 'deleted')),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

-- Migrate constraint: available -> active (idempotent for existing tables)
do $$ begin
    alter table public.items drop constraint if exists items_status_check;
    update public.items set status = 'active' where status = 'available';
    alter table public.items alter column status set default 'active';
    alter table public.items add constraint items_status_check
        check (status in ('active', 'sold', 'deleted'));
exception when others then null;
end $$;

create index if not exists items_seller_id_idx on public.items(seller_id);
create index if not exists items_status_idx on public.items(status);
create index if not exists items_tags_gin_idx on public.items using gin(tags);
create index if not exists items_created_at_idx on public.items(created_at desc);

alter table public.items enable row level security;

drop policy if exists "items_select_available" on public.items;
create policy "items_select_available" on public.items
    for select using (status = 'active' or auth.uid() = seller_id);

drop policy if exists "items_insert_own" on public.items;
create policy "items_insert_own" on public.items
    for insert with check (auth.uid() = seller_id);

drop policy if exists "items_update_own" on public.items;
create policy "items_update_own" on public.items
    for update using (auth.uid() = seller_id);

drop policy if exists "items_delete_own" on public.items;
create policy "items_delete_own" on public.items
    for delete using (auth.uid() = seller_id);

-- Auto-update updated_at
create or replace function public.update_updated_at()
returns trigger language plpgsql as $$
begin
    new.updated_at = now();
    return new;
exception when others then
    raise exception 'operation_failed' using errcode = 'P0001';
end;
$$;

drop trigger if exists items_updated_at on public.items;
create trigger items_updated_at
    before update on public.items
    for each row execute procedure public.update_updated_at();

-- ============================================================
-- ITEM VIEWS (browsing history)
-- ============================================================
create table if not exists public.item_views (
    id uuid primary key default uuid_generate_v4(),
    user_id uuid not null references public.profiles(id) on delete cascade,
    item_id uuid not null references public.items(id) on delete cascade,
    viewed_at timestamptz not null default now()
);

create index if not exists item_views_user_id_idx on public.item_views(user_id, viewed_at desc);

alter table public.item_views enable row level security;

drop policy if exists "item_views_own" on public.item_views;
create policy "item_views_own" on public.item_views
    for all using (auth.uid() = user_id);

-- ============================================================
-- SEARCH HISTORY
-- ============================================================
create table if not exists public.search_history (
    id uuid primary key default uuid_generate_v4(),
    user_id uuid not null references public.profiles(id) on delete cascade,
    keyword text not null,
    searched_at timestamptz not null default now()
);

create index if not exists search_history_user_id_idx on public.search_history(user_id, searched_at desc);

alter table public.search_history enable row level security;

drop policy if exists "search_history_own" on public.search_history;
create policy "search_history_own" on public.search_history
    for all using (auth.uid() = user_id);

-- ============================================================
-- CONVERSATIONS (one per item per buyer)
-- ============================================================
create table if not exists public.conversations (
    id uuid primary key default uuid_generate_v4(),
    item_id uuid not null references public.items(id) on delete cascade,
    buyer_id uuid not null references public.profiles(id) on delete cascade,
    seller_id uuid not null references public.profiles(id) on delete cascade,
    created_at timestamptz not null default now(),
    unique(item_id, buyer_id)
);

create index if not exists conversations_buyer_idx on public.conversations(buyer_id);
create index if not exists conversations_seller_idx on public.conversations(seller_id);

alter table public.conversations enable row level security;

drop policy if exists "conversations_participant" on public.conversations;
create policy "conversations_participant" on public.conversations
    for all using (auth.uid() = buyer_id or auth.uid() = seller_id);

-- ============================================================
-- MESSAGES
-- ============================================================
create table if not exists public.messages (
    id uuid primary key default uuid_generate_v4(),
    conversation_id uuid not null references public.conversations(id) on delete cascade,
    sender_id uuid not null references public.profiles(id) on delete cascade,
    content text not null,
    is_read boolean not null default false,
    created_at timestamptz not null default now()
);

create index if not exists messages_conversation_idx on public.messages(conversation_id, created_at asc);

alter table public.messages enable row level security;

drop policy if exists "messages_participant" on public.messages;
create policy "messages_participant" on public.messages
    for all using (
        exists (
            select 1 from public.conversations c
            where c.id = conversation_id
            and (c.buyer_id = auth.uid() or c.seller_id = auth.uid())
        )
    );

-- ============================================================
-- STORAGE BUCKET
-- ============================================================
insert into storage.buckets (id, name, public)
values ('item-images', 'item-images', true)
on conflict do nothing;

drop policy if exists "item_images_select" on storage.objects;
create policy "item_images_select" on storage.objects
    for select using (bucket_id = 'item-images');

drop policy if exists "item_images_insert" on storage.objects;
create policy "item_images_insert" on storage.objects
    for insert with check (
        bucket_id = 'item-images' and auth.uid() is not null
    );

drop policy if exists "item_images_delete_own" on storage.objects;
create policy "item_images_delete_own" on storage.objects
    for delete using (
        bucket_id = 'item-images' and auth.uid()::text = (storage.foldername(name))[1]
    );
-- ============================================================
-- USER TAGS (personalization interest tags)
-- ============================================================
create table if not exists public.user_tags (
    id          uuid        primary key default uuid_generate_v4(),
    user_id     uuid        not null references public.profiles(id) on delete cascade,
    tag         text        not null,
    weight      integer     not null default 1,
    updated_at  timestamptz not null default now()
);

-- One row per (user, tag)
create unique index if not exists user_tags_user_tag_uidx on public.user_tags(user_id, tag);
create index if not exists user_tags_user_id_weight_idx  on public.user_tags(user_id, weight desc);

alter table public.user_tags enable row level security;

drop policy if exists "user_tags_own" on public.user_tags;
create policy "user_tags_own" on public.user_tags
    for all using (auth.uid() = user_id);

-- ============================================================
-- ITEMS: add view_count for cold-start ranking
-- ============================================================
alter table public.items
    add column if not exists view_count integer not null default 0;

create index if not exists items_view_count_idx on public.items(view_count desc);

create or replace function public.increment_item_view_count()
returns trigger language plpgsql security definer set search_path = public as $$
begin
    update public.items set view_count = view_count + 1 where id = new.item_id;
    return new;
exception when others then
    raise exception 'view_count_update_failed' using errcode = 'P0001';
end;
$$;

drop trigger if exists item_views_increment_count on public.item_views;
create trigger item_views_increment_count
    after insert on public.item_views
    for each row execute procedure public.increment_item_view_count();

-- ============================================================
-- Upsert user tags + enforce 100-tag cap per user
-- ============================================================
create or replace function public.upsert_user_tags(
    p_user_id uuid,
    p_tags    text[]
)
returns void language plpgsql security definer set search_path = public as $$
declare
    v_tag   text;
    v_count integer;
begin
    foreach v_tag in array p_tags loop
        insert into public.user_tags (user_id, tag, weight, updated_at)
        values (p_user_id, v_tag, 1, now())
        on conflict (user_id, tag)
        do update set
            weight     = public.user_tags.weight + 1,
            updated_at = now();
    end loop;

    select count(*) into v_count from public.user_tags where user_id = p_user_id;
    if v_count > 100 then
        delete from public.user_tags
        where id in (
            select id from public.user_tags
            where user_id = p_user_id
            order by weight asc, updated_at asc
            limit (v_count - 100)
        );
    end if;
exception when others then
    raise exception 'operation_failed' using errcode = 'P0001';
end;
$$;

-- ============================================================
-- Personalized recommendations with cold-start fallback
-- ============================================================
create or replace function public.get_recommendations(
    p_user_id  uuid,
    p_limit    integer default 20,
    p_offset   integer default 0
)
returns setof public.items language plpgsql security definer set search_path = public as $$
declare
    v_tags text[];
begin
    select array_agg(tag order by weight desc)
    into v_tags
    from (
        select tag, weight
        from public.user_tags
        where user_id = p_user_id
        order by weight desc
        limit 10
    ) t;

    if v_tags is null or array_length(v_tags, 1) = 0 then
        return query
            select * from public.items
            where status = 'active'
              and seller_id != p_user_id
            order by view_count desc, created_at desc
            limit p_limit offset p_offset;
    else
        return query
            select i.*
            from public.items i
            where i.status = 'active'
              and i.seller_id != p_user_id
              and i.tags && v_tags
            order by
                cardinality(array(
                    select unnest(i.tags) intersect select unnest(v_tags)
                )) desc,
                i.view_count desc,
                i.created_at desc
            limit p_limit offset p_offset;
    end if;
exception when others then
    raise exception 'operation_failed' using errcode = 'P0001';
end;
$$;

-- ============================================================
-- PROFILES: add balance for simulated wallet
-- ============================================================
alter table public.profiles
    add column if not exists balance numeric(10,2) not null default 0;

-- ============================================================
-- CONVERSATIONS: add order_status for transaction flow
-- ============================================================
alter table public.conversations
    add column if not exists order_status text not null default 'none';

do $$ begin
    alter table public.conversations
        add constraint conversations_order_status_check
        check (order_status in ('none','paid','shipped','completed'));
exception when duplicate_object then null;
end $$;

-- ============================================================
-- RPC: update order status with role validation + balance transfer
-- ============================================================
create or replace function public.update_order_status(
    p_conversation_id uuid,
    p_status text,
    p_user_id uuid
)
returns void language plpgsql security definer set search_path = public as $$
declare
    v_conv public.conversations;
    v_item public.items;
begin
    select * into v_conv from public.conversations where id = p_conversation_id;
    if not found then
        raise exception 'conversation_not_found' using errcode = 'P0001';
    end if;

    select * into v_item from public.items where id = v_conv.item_id;

    if p_status = 'paid' then
        if p_user_id != v_conv.buyer_id then
            raise exception 'only_buyer_can_pay' using errcode = 'P0001';
        end if;
        if v_conv.order_status != 'none' then
            raise exception 'invalid_status_transition' using errcode = 'P0001';
        end if;
        update public.profiles set balance = balance - v_item.price where id = v_conv.buyer_id;
        update public.profiles set balance = balance + v_item.price where id = v_conv.seller_id;

    elsif p_status = 'shipped' then
        if p_user_id != v_conv.seller_id then
            raise exception 'only_seller_can_ship' using errcode = 'P0001';
        end if;
        if v_conv.order_status != 'paid' then
            raise exception 'invalid_status_transition' using errcode = 'P0001';
        end if;
        update public.items set status = 'sold' where id = v_conv.item_id;
    else
        raise exception 'invalid_status' using errcode = 'P0001';
    end if;

    update public.conversations set order_status = p_status where id = p_conversation_id;
exception when others then
    raise;
end;
$$;

-- ============================================================
-- RPC: recharge balance (simulated top-up)
-- ============================================================
create or replace function public.recharge_balance(
    p_user_id uuid,
    p_amount numeric
)
returns void language plpgsql security definer set search_path = public as $$
begin
    update public.profiles set balance = balance + p_amount where id = p_user_id;
end;
$$;

-- ============================================================
-- RPC: relist item (sold -> active, seller only)
-- ============================================================
create or replace function public.relist_item(
    p_item_id uuid,
    p_user_id uuid
)
returns void language plpgsql security definer set search_path = public as $$
begin
    update public.items
    set status = 'active'
    where id = p_item_id
      and seller_id = p_user_id
      and status = 'sold';
    if not found then
        raise exception 'relist_failed' using errcode = 'P0001';
    end if;
end;
$$;
