CREATE EXTENSION IF NOT EXISTS pgcrypto;

ALTER TABLE public.tours
    ADD COLUMN IF NOT EXISTS description text NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS start_location text NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS destination text NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS start_date date,
    ADD COLUMN IF NOT EXISTS end_date date,
    ADD COLUMN IF NOT EXISTS status text NOT NULL DEFAULT 'upcoming',
    ADD COLUMN IF NOT EXISTS bus_count integer NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS passenger_count integer NOT NULL DEFAULT 0;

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
    seat_count integer NOT NULL DEFAULT 1,
    price_per_seat numeric(12, 2) NOT NULL DEFAULT 1,
    approved_extras numeric(12, 2) NOT NULL DEFAULT 0,
    discount_amount numeric(12, 2) NOT NULL DEFAULT 0,
    total_amount numeric(12, 2) NOT NULL DEFAULT 0,
    paid_amount numeric(12, 2) NOT NULL DEFAULT 0,
    remaining_balance numeric(12, 2) NOT NULL DEFAULT 0,
    payment_status text NOT NULL DEFAULT 'PENDING',
    seat_allocation_status text NOT NULL DEFAULT 'RESERVED',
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
    passenger_name text NOT NULL DEFAULT '',
    seat_label text,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT booking_passengers_booking_tour_fkey
        FOREIGN KEY (booking_id, tour_id) REFERENCES public.bookings(id, tour_id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS public.payments (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tour_id uuid NOT NULL REFERENCES public.tours(id) ON DELETE CASCADE,
    booking_id uuid NOT NULL,
    amount numeric(12, 2) NOT NULL,
    payment_method text NOT NULL DEFAULT 'CASH',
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

ALTER TABLE public.families
    ADD COLUMN IF NOT EXISTS tour_id uuid REFERENCES public.tours(id) ON DELETE CASCADE,
    ADD COLUMN IF NOT EXISTS family_code text,
    ADD COLUMN IF NOT EXISTS family_name text,
    ADD COLUMN IF NOT EXISTS created_by uuid REFERENCES auth.users(id) ON DELETE RESTRICT,
    ADD COLUMN IF NOT EXISTS created_at timestamptz NOT NULL DEFAULT now();

ALTER TABLE public.bookings
    ADD COLUMN IF NOT EXISTS tour_id uuid REFERENCES public.tours(id) ON DELETE CASCADE,
    ADD COLUMN IF NOT EXISTS family_id uuid,
    ADD COLUMN IF NOT EXISTS booking_code text,
    ADD COLUMN IF NOT EXISTS seat_count integer NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS price_per_seat numeric(12, 2) NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS approved_extras numeric(12, 2) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS discount_amount numeric(12, 2) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS total_amount numeric(12, 2) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS paid_amount numeric(12, 2) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS remaining_balance numeric(12, 2) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS payment_status text NOT NULL DEFAULT 'PENDING',
    ADD COLUMN IF NOT EXISTS seat_allocation_status text NOT NULL DEFAULT 'RESERVED',
    ADD COLUMN IF NOT EXISTS created_at timestamptz NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS updated_at timestamptz NOT NULL DEFAULT now();

ALTER TABLE public.booking_passengers
    ADD COLUMN IF NOT EXISTS tour_id uuid REFERENCES public.tours(id) ON DELETE CASCADE,
    ADD COLUMN IF NOT EXISTS booking_id uuid REFERENCES public.bookings(id) ON DELETE CASCADE,
    ADD COLUMN IF NOT EXISTS passenger_user_id uuid REFERENCES auth.users(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS passenger_name text NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS seat_label text,
    ADD COLUMN IF NOT EXISTS created_at timestamptz NOT NULL DEFAULT now();

ALTER TABLE public.payments
    ADD COLUMN IF NOT EXISTS tour_id uuid REFERENCES public.tours(id) ON DELETE CASCADE,
    ADD COLUMN IF NOT EXISTS booking_id uuid REFERENCES public.bookings(id) ON DELETE RESTRICT,
    ADD COLUMN IF NOT EXISTS amount numeric(12, 2),
    ADD COLUMN IF NOT EXISTS payment_method text NOT NULL DEFAULT 'CASH',
    ADD COLUMN IF NOT EXISTS paid_at date NOT NULL DEFAULT CURRENT_DATE,
    ADD COLUMN IF NOT EXISTS reference_note text,
    ADD COLUMN IF NOT EXISTS recorded_by uuid REFERENCES auth.users(id) ON DELETE RESTRICT,
    ADD COLUMN IF NOT EXISTS created_at timestamptz NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS updated_at timestamptz NOT NULL DEFAULT now();

ALTER TABLE public.audit_logs
    ADD COLUMN IF NOT EXISTS tour_id uuid REFERENCES public.tours(id) ON DELETE RESTRICT,
    ADD COLUMN IF NOT EXISTS entity_type text,
    ADD COLUMN IF NOT EXISTS entity_id uuid,
    ADD COLUMN IF NOT EXISTS action text,
    ADD COLUMN IF NOT EXISTS actor_id uuid REFERENCES auth.users(id) ON DELETE RESTRICT,
    ADD COLUMN IF NOT EXISTS old_data jsonb,
    ADD COLUMN IF NOT EXISTS new_data jsonb,
    ADD COLUMN IF NOT EXISTS created_at timestamptz NOT NULL DEFAULT now();

CREATE UNIQUE INDEX IF NOT EXISTS families_tour_code_unique
    ON public.families (tour_id, family_code);
CREATE UNIQUE INDEX IF NOT EXISTS families_id_tour_unique
    ON public.families (id, tour_id);
CREATE UNIQUE INDEX IF NOT EXISTS bookings_tour_code_unique
    ON public.bookings (tour_id, booking_code);
CREATE UNIQUE INDEX IF NOT EXISTS bookings_id_tour_unique
    ON public.bookings (id, tour_id);
CREATE INDEX IF NOT EXISTS bookings_tour_created_idx
    ON public.bookings (tour_id, created_at DESC);
CREATE INDEX IF NOT EXISTS booking_passengers_booking_idx
    ON public.booking_passengers (booking_id);
CREATE INDEX IF NOT EXISTS payments_booking_paid_at_idx
    ON public.payments (booking_id, paid_at DESC);
CREATE INDEX IF NOT EXISTS payments_tour_idx
    ON public.payments (tour_id);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'bookings_family_tour_fkey'
          AND conrelid = 'public.bookings'::regclass
    ) THEN
        ALTER TABLE public.bookings
            ADD CONSTRAINT bookings_family_tour_fkey
            FOREIGN KEY (family_id, tour_id) REFERENCES public.families(id, tour_id) ON DELETE RESTRICT;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'booking_passengers_booking_tour_fkey'
          AND conrelid = 'public.booking_passengers'::regclass
    ) THEN
        ALTER TABLE public.booking_passengers
            ADD CONSTRAINT booking_passengers_booking_tour_fkey
            FOREIGN KEY (booking_id, tour_id) REFERENCES public.bookings(id, tour_id) ON DELETE CASCADE;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'payments_booking_tour_fkey'
          AND conrelid = 'public.payments'::regclass
    ) THEN
        ALTER TABLE public.payments
            ADD CONSTRAINT payments_booking_tour_fkey
            FOREIGN KEY (booking_id, tour_id) REFERENCES public.bookings(id, tour_id) ON DELETE RESTRICT;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'bookings_payment_status_check'
          AND conrelid = 'public.bookings'::regclass
    ) THEN
        ALTER TABLE public.bookings ADD CONSTRAINT bookings_payment_status_check
            CHECK (payment_status IN ('PENDING', 'PARTIAL', 'PAID'));
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'bookings_seat_status_check'
          AND conrelid = 'public.bookings'::regclass
    ) THEN
        ALTER TABLE public.bookings ADD CONSTRAINT bookings_seat_status_check
            CHECK (seat_allocation_status IN ('AVAILABLE', 'RESERVED', 'OCCUPIED', 'BLOCKED'));
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'payments_method_check'
          AND conrelid = 'public.payments'::regclass
    ) THEN
        ALTER TABLE public.payments ADD CONSTRAINT payments_method_check
            CHECK (payment_method IN ('CASH', 'BANK_TRANSFER', 'UPI'));
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'payments_amount_positive_check'
          AND conrelid = 'public.payments'::regclass
    ) THEN
        ALTER TABLE public.payments ADD CONSTRAINT payments_amount_positive_check CHECK (amount > 0);
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'bookings_seat_count_positive_check'
          AND conrelid = 'public.bookings'::regclass
    ) THEN
        ALTER TABLE public.bookings ADD CONSTRAINT bookings_seat_count_positive_check CHECK (seat_count > 0);
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'bookings_price_positive_check'
          AND conrelid = 'public.bookings'::regclass
    ) THEN
        ALTER TABLE public.bookings ADD CONSTRAINT bookings_price_positive_check CHECK (price_per_seat > 0);
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'bookings_extras_nonnegative_check'
          AND conrelid = 'public.bookings'::regclass
    ) THEN
        ALTER TABLE public.bookings ADD CONSTRAINT bookings_extras_nonnegative_check CHECK (approved_extras >= 0);
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'bookings_discount_nonnegative_check'
          AND conrelid = 'public.bookings'::regclass
    ) THEN
        ALTER TABLE public.bookings ADD CONSTRAINT bookings_discount_nonnegative_check CHECK (discount_amount >= 0);
    END IF;
END
$$;

CREATE OR REPLACE FUNCTION public.yatra_is_payment_manager(target_tour_id uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
    SELECT auth.uid() IS NOT NULL AND EXISTS (
        SELECT 1
        FROM public.tour_memberships membership
        WHERE membership.tour_id = target_tour_id
          AND membership.user_id = auth.uid()
          AND lower(membership.status) = 'approved'
          AND (
              lower(membership.role) IN ('super_admin', 'organizer')
              OR (
                  lower(membership.role) = 'team_member'
                  AND coalesce(membership.can_record_payments, false)
              )
          )
    );
$$;

CREATE OR REPLACE FUNCTION public.yatra_is_approved_booking_passenger(target_booking_id uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
    SELECT auth.uid() IS NOT NULL AND EXISTS (
        SELECT 1
        FROM public.booking_passengers passenger
        JOIN public.bookings booking
          ON booking.id = passenger.booking_id
         AND booking.tour_id = passenger.tour_id
        JOIN public.tour_memberships membership
          ON membership.tour_id = booking.tour_id
         AND membership.user_id = auth.uid()
        WHERE passenger.booking_id = target_booking_id
          AND passenger.passenger_user_id = auth.uid()
          AND lower(membership.role) = 'passenger'
          AND lower(membership.status) = 'approved'
    );
$$;

REVOKE ALL ON FUNCTION public.yatra_is_payment_manager(uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.yatra_is_approved_booking_passenger(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.yatra_is_payment_manager(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.yatra_is_approved_booking_passenger(uuid) TO authenticated;

ALTER TABLE public.tours ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.tour_memberships ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS tours_read_for_members ON public.tours;
CREATE POLICY tours_read_for_members ON public.tours
FOR SELECT TO authenticated
USING (
    EXISTS (
        SELECT 1
        FROM public.tour_memberships membership
        WHERE membership.tour_id = tours.id
          AND membership.user_id = auth.uid()
    )
);

DROP POLICY IF EXISTS tour_memberships_read_own ON public.tour_memberships;
CREATE POLICY tour_memberships_read_own ON public.tour_memberships
FOR SELECT TO authenticated
USING (user_id = auth.uid());

REVOKE ALL ON public.tours, public.tour_memberships FROM anon, authenticated;
GRANT SELECT ON public.tours, public.tour_memberships TO authenticated;

CREATE OR REPLACE FUNCTION public.yatra_normalize_booking_amounts()
RETURNS trigger
LANGUAGE plpgsql
SET search_path = pg_catalog, public
AS $$
DECLARE
    computed_total numeric(12, 2);
BEGIN
    computed_total := round(
        (NEW.seat_count * NEW.price_per_seat) + NEW.approved_extras - NEW.discount_amount,
        2
    );
    IF NEW.seat_count <= 0 OR NEW.price_per_seat <= 0 OR
       NEW.approved_extras < 0 OR NEW.discount_amount < 0 OR computed_total <= 0 THEN
        RAISE EXCEPTION 'Invalid booking amounts';
    END IF;
    IF TG_OP = 'INSERT' THEN
        NEW.paid_amount := 0;
    END IF;
    IF NEW.paid_amount < 0 OR NEW.paid_amount > computed_total THEN
        RAISE EXCEPTION 'Paid amount cannot exceed the booking total';
    END IF;
    NEW.total_amount := computed_total;
    NEW.remaining_balance := computed_total - NEW.paid_amount;
    NEW.payment_status := CASE
        WHEN NEW.paid_amount = 0 THEN 'PENDING'
        WHEN NEW.paid_amount < computed_total THEN 'PARTIAL'
        ELSE 'PAID'
    END;
    NEW.updated_at := now();
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS bookings_normalize_amounts ON public.bookings;
CREATE TRIGGER bookings_normalize_amounts
BEFORE INSERT OR UPDATE OF seat_count, price_per_seat, approved_extras, discount_amount, paid_amount
ON public.bookings
FOR EACH ROW EXECUTE FUNCTION public.yatra_normalize_booking_amounts();

CREATE OR REPLACE FUNCTION public.yatra_validate_payment()
RETURNS trigger
LANGUAGE plpgsql
SET search_path = pg_catalog, public
AS $$
DECLARE
    booking_tour_id uuid;
BEGIN
    SELECT booking.tour_id
      INTO booking_tour_id
      FROM public.bookings booking
     WHERE booking.id = NEW.booking_id;
    IF booking_tour_id IS NULL OR booking_tour_id <> NEW.tour_id THEN
        RAISE EXCEPTION 'Payment tour must match the booking tour';
    END IF;
    IF NEW.amount <= 0 OR NEW.payment_method NOT IN ('CASH', 'BANK_TRANSFER', 'UPI') THEN
        RAISE EXCEPTION 'Invalid offline payment entry';
    END IF;
    IF TG_OP = 'INSERT' THEN
        IF NEW.recorded_by IS NULL THEN
            NEW.recorded_by := auth.uid();
        END IF;
        IF NEW.recorded_by IS NULL OR
           (auth.uid() IS NOT NULL AND NEW.recorded_by <> auth.uid()) THEN
            RAISE EXCEPTION 'recorded_by must match the authenticated user';
        END IF;
    ELSE
        NEW.recorded_by := OLD.recorded_by;
    END IF;
    NEW.updated_at := now();
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS payments_validate_before_write ON public.payments;
CREATE TRIGGER payments_validate_before_write
BEFORE INSERT OR UPDATE ON public.payments
FOR EACH ROW EXECUTE FUNCTION public.yatra_validate_payment();

CREATE OR REPLACE FUNCTION public.yatra_sync_booking_payment_totals()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
DECLARE
    affected_booking_id uuid;
    booking_total numeric(12, 2);
    booking_paid numeric(12, 2);
    target_ids uuid[];
BEGIN
    target_ids := ARRAY[]::uuid[];
    IF TG_OP <> 'INSERT' THEN
        target_ids := array_append(target_ids, OLD.booking_id);
    END IF;
    IF TG_OP <> 'DELETE' THEN
        target_ids := array_append(target_ids, NEW.booking_id);
    END IF;

    FOREACH affected_booking_id IN ARRAY target_ids LOOP
        SELECT booking.total_amount
          INTO booking_total
          FROM public.bookings booking
         WHERE booking.id = affected_booking_id
         FOR UPDATE;
        IF NOT FOUND THEN
            CONTINUE;
        END IF;
        SELECT coalesce(sum(payment.amount), 0)
          INTO booking_paid
          FROM public.payments payment
         WHERE payment.booking_id = affected_booking_id;
        IF booking_paid > booking_total THEN
            RAISE EXCEPTION 'Payments cannot exceed the booking total';
        END IF;
        UPDATE public.bookings
           SET paid_amount = booking_paid,
               remaining_balance = booking_total - booking_paid,
               payment_status = CASE
                   WHEN booking_paid = 0 THEN 'PENDING'
                   WHEN booking_paid < booking_total THEN 'PARTIAL'
                   ELSE 'PAID'
               END,
               updated_at = now()
         WHERE id = affected_booking_id;
    END LOOP;
    RETURN NULL;
END;
$$;

DROP TRIGGER IF EXISTS payments_sync_booking_totals ON public.payments;
CREATE TRIGGER payments_sync_booking_totals
AFTER INSERT OR UPDATE OR DELETE ON public.payments
FOR EACH ROW EXECUTE FUNCTION public.yatra_sync_booking_payment_totals();

UPDATE public.bookings booking
   SET paid_amount = coalesce((
       SELECT sum(payment.amount)
         FROM public.payments payment
        WHERE payment.booking_id = booking.id
   ), 0);

CREATE OR REPLACE FUNCTION public.yatra_audit_payment_mutation()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
DECLARE
    payment_row public.payments%ROWTYPE;
    old_payload jsonb;
    new_payload jsonb;
BEGIN
    IF TG_OP = 'DELETE' THEN
        payment_row := OLD;
        old_payload := to_jsonb(OLD);
    ELSE
        payment_row := NEW;
        new_payload := to_jsonb(NEW);
        IF TG_OP = 'UPDATE' THEN
            old_payload := to_jsonb(OLD);
        END IF;
    END IF;
    INSERT INTO public.audit_logs (
        tour_id, entity_type, entity_id, action, actor_id, old_data, new_data
    ) VALUES (
        payment_row.tour_id,
        'payment',
        payment_row.id,
        TG_OP,
        auth.uid(),
        old_payload,
        new_payload
    );
    RETURN NULL;
END;
$$;

DROP TRIGGER IF EXISTS payments_write_audit ON public.payments;
CREATE TRIGGER payments_write_audit
AFTER INSERT OR UPDATE OR DELETE ON public.payments
FOR EACH ROW EXECUTE FUNCTION public.yatra_audit_payment_mutation();

CREATE OR REPLACE FUNCTION public.yatra_prevent_audit_mutation()
RETURNS trigger
LANGUAGE plpgsql
SET search_path = pg_catalog, public
AS $$
BEGIN
    RAISE EXCEPTION 'Audit log entries are immutable';
END;
$$;

DROP TRIGGER IF EXISTS audit_logs_immutable ON public.audit_logs;
CREATE TRIGGER audit_logs_immutable
BEFORE UPDATE OR DELETE ON public.audit_logs
FOR EACH ROW EXECUTE FUNCTION public.yatra_prevent_audit_mutation();

ALTER TABLE public.families ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.bookings ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.booking_passengers ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.payments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.audit_logs ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS families_manager_access ON public.families;
CREATE POLICY families_manager_access ON public.families
FOR ALL TO authenticated
USING (public.yatra_is_payment_manager(tour_id))
WITH CHECK (public.yatra_is_payment_manager(tour_id));

DROP POLICY IF EXISTS bookings_manager_access ON public.bookings;
CREATE POLICY bookings_manager_access ON public.bookings
FOR ALL TO authenticated
USING (public.yatra_is_payment_manager(tour_id))
WITH CHECK (public.yatra_is_payment_manager(tour_id));

DROP POLICY IF EXISTS bookings_passenger_read_own ON public.bookings;
CREATE POLICY bookings_passenger_read_own ON public.bookings
FOR SELECT TO authenticated
USING (public.yatra_is_approved_booking_passenger(id));

DROP POLICY IF EXISTS booking_passengers_manager_access ON public.booking_passengers;
CREATE POLICY booking_passengers_manager_access ON public.booking_passengers
FOR ALL TO authenticated
USING (public.yatra_is_payment_manager(tour_id))
WITH CHECK (public.yatra_is_payment_manager(tour_id));

DROP POLICY IF EXISTS booking_passengers_read_own ON public.booking_passengers;
CREATE POLICY booking_passengers_read_own ON public.booking_passengers
FOR SELECT TO authenticated
USING (
    passenger_user_id = auth.uid()
    AND public.yatra_is_approved_booking_passenger(booking_id)
);

DROP POLICY IF EXISTS payments_manager_access ON public.payments;
CREATE POLICY payments_manager_access ON public.payments
FOR ALL TO authenticated
USING (public.yatra_is_payment_manager(tour_id))
WITH CHECK (public.yatra_is_payment_manager(tour_id));

DROP POLICY IF EXISTS audit_logs_manager_read ON public.audit_logs;
CREATE POLICY audit_logs_manager_read ON public.audit_logs
FOR SELECT TO authenticated
USING (public.yatra_is_payment_manager(tour_id));

REVOKE ALL ON public.families, public.bookings, public.booking_passengers,
    public.payments, public.audit_logs FROM anon, authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON public.families TO authenticated;
GRANT SELECT ON public.bookings TO authenticated;
GRANT INSERT (tour_id, family_id, booking_code, seat_count, price_per_seat,
    approved_extras, discount_amount, seat_allocation_status)
    ON public.bookings TO authenticated;
GRANT UPDATE (family_id, booking_code, seat_count, price_per_seat,
    approved_extras, discount_amount, seat_allocation_status)
    ON public.bookings TO authenticated;
GRANT DELETE ON public.bookings TO authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON public.booking_passengers TO authenticated;
GRANT SELECT ON public.payments TO authenticated;
GRANT INSERT (tour_id, booking_id, amount, payment_method, paid_at, reference_note, recorded_by)
    ON public.payments TO authenticated;
GRANT UPDATE (amount, payment_method, paid_at, reference_note, recorded_by)
    ON public.payments TO authenticated;
GRANT DELETE ON public.payments TO authenticated;
GRANT SELECT ON public.audit_logs TO authenticated;

CREATE OR REPLACE VIEW public.passenger_booking_payment_summary
WITH (security_barrier = true)
AS
SELECT
    booking.id AS booking_id,
    booking.tour_id,
    booking.booking_code,
    booking.seat_count,
    booking.total_amount,
    booking.paid_amount,
    booking.remaining_balance,
    booking.payment_status,
    booking.seat_allocation_status
FROM public.bookings booking
WHERE public.yatra_is_approved_booking_passenger(booking.id);

REVOKE ALL ON public.passenger_booking_payment_summary FROM anon, authenticated;
GRANT SELECT ON public.passenger_booking_payment_summary TO authenticated;
