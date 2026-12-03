CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE TABLE IF NOT EXISTS public.tours (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name text NOT NULL DEFAULT 'YATRA Tour',
    description text NOT NULL DEFAULT '',
    start_location text NOT NULL DEFAULT '',
    destination text NOT NULL DEFAULT '',
    start_date date,
    end_date date,
    status text NOT NULL DEFAULT 'upcoming',
    bus_count integer NOT NULL DEFAULT 1,
    passenger_count integer NOT NULL DEFAULT 0
);

ALTER TABLE public.tours
    ADD COLUMN IF NOT EXISTS description text NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS start_location text NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS destination text NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS start_date date,
    ADD COLUMN IF NOT EXISTS end_date date,
    ADD COLUMN IF NOT EXISTS status text NOT NULL DEFAULT 'upcoming',
    ADD COLUMN IF NOT EXISTS bus_count integer NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS passenger_count integer NOT NULL DEFAULT 0;

CREATE TABLE IF NOT EXISTS public.tour_memberships (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    tour_id uuid NOT NULL REFERENCES public.tours(id) ON DELETE CASCADE,
    role text NOT NULL,
    status text NOT NULL DEFAULT 'pending',
    assigned_permissions text[] NOT NULL DEFAULT '{}',
    can_record_payments boolean NOT NULL DEFAULT false,
    assigned_bus_number text,
    joined_at timestamptz,
    status_reason text,
    UNIQUE (user_id, tour_id)
);

ALTER TABLE public.tour_memberships
    ADD COLUMN IF NOT EXISTS can_record_payments boolean NOT NULL DEFAULT false;

CREATE TABLE IF NOT EXISTS public.families (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tour_id uuid NOT NULL REFERENCES public.tours(id) ON DELETE CASCADE,
    family_code text NOT NULL,
    family_name text NOT NULL,
    created_by uuid NOT NULL DEFAULT auth.uid() REFERENCES auth.users(id) ON DELETE RESTRICT,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT families_tour_code_unique UNIQUE (tour_id, family_code),
    CONSTRAINT families_id_tour_unique UNIQUE (id, tour_id)
);

CREATE TABLE IF NOT EXISTS public.bookings (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tour_id uuid NOT NULL REFERENCES public.tours(id) ON DELETE CASCADE,
    family_id uuid NOT NULL,
    booking_code text NOT NULL,
    seat_count integer NOT NULL CHECK (seat_count > 0),
    price_per_seat numeric(12, 2) NOT NULL CHECK (price_per_seat > 0),
    approved_extras numeric(12, 2) NOT NULL DEFAULT 0 CHECK (approved_extras >= 0),
    discount_amount numeric(12, 2) NOT NULL DEFAULT 0 CHECK (discount_amount >= 0),
    total_amount numeric(12, 2) NOT NULL DEFAULT 0,
    paid_amount numeric(12, 2) NOT NULL DEFAULT 0,
    remaining_balance numeric(12, 2) NOT NULL DEFAULT 0,
    payment_status text NOT NULL DEFAULT 'PENDING'
        CHECK (payment_status IN ('PENDING', 'PARTIAL', 'PAID')),
    seat_allocation_status text NOT NULL DEFAULT 'RESERVED'
        CHECK (seat_allocation_status IN ('AVAILABLE', 'RESERVED', 'OCCUPIED', 'BLOCKED')),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT bookings_family_tour_fkey
        FOREIGN KEY (family_id, tour_id) REFERENCES public.families(id, tour_id) ON DELETE RESTRICT,
    CONSTRAINT bookings_tour_code_unique UNIQUE (tour_id, booking_code),
    CONSTRAINT bookings_id_tour_unique UNIQUE (id, tour_id)
);

CREATE TABLE IF NOT EXISTS public.booking_passengers (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tour_id uuid NOT NULL REFERENCES public.tours(id) ON DELETE CASCADE,
    booking_id uuid NOT NULL,
    passenger_user_id uuid REFERENCES auth.users(id) ON DELETE SET NULL,
    passenger_name text NOT NULL,
    seat_label text,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT booking_passengers_booking_tour_fkey
        FOREIGN KEY (booking_id, tour_id) REFERENCES public.bookings(id, tour_id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS public.payments (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tour_id uuid NOT NULL REFERENCES public.tours(id) ON DELETE CASCADE,
    booking_id uuid NOT NULL,
    amount numeric(12, 2) NOT NULL CHECK (amount > 0),
    payment_method text NOT NULL DEFAULT 'CASH'
        CHECK (payment_method IN ('CASH', 'BANK_TRANSFER', 'UPI')),
    paid_at date NOT NULL DEFAULT CURRENT_DATE,
    reference_note text,
    recorded_by uuid NOT NULL DEFAULT auth.uid() REFERENCES auth.users(id) ON DELETE RESTRICT,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT payments_booking_tour_fkey
        FOREIGN KEY (booking_id, tour_id) REFERENCES public.bookings(id, tour_id) ON DELETE RESTRICT
);

CREATE TABLE IF NOT EXISTS public.audit_logs (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tour_id uuid NOT NULL REFERENCES public.tours(id) ON DELETE RESTRICT,
    entity_type text NOT NULL,
    entity_id uuid NOT NULL,
    action text NOT NULL,
    actor_id uuid REFERENCES auth.users(id) ON DELETE RESTRICT,
    old_data jsonb,
    new_data jsonb,
    created_at timestamptz NOT NULL DEFAULT now()
);
