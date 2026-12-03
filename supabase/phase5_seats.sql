-- Phase 5: 2D Bus Seat Planner & Reassignment Audit (Idempotent Migration)

CREATE EXTENSION IF NOT EXISTS pgcrypto;

ALTER TABLE public.tour_memberships
    ADD COLUMN IF NOT EXISTS can_manage_seats boolean NOT NULL DEFAULT false;

CREATE TABLE IF NOT EXISTS public.buses (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tour_id uuid NOT NULL REFERENCES public.tours(id) ON DELETE CASCADE,
    bus_number text NOT NULL,
    bus_name text NOT NULL DEFAULT 'Tour Coach',
    layout_type text NOT NULL DEFAULT '2+3',
    total_seats integer NOT NULL DEFAULT 56,
    driver_name text,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT buses_tour_number_unique UNIQUE (tour_id, bus_number),
    CONSTRAINT buses_id_tour_unique UNIQUE (id, tour_id)
);

CREATE TABLE IF NOT EXISTS public.seats (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tour_id uuid NOT NULL REFERENCES public.tours(id) ON DELETE CASCADE,
    bus_id uuid NOT NULL,
    seat_label text NOT NULL,
    row_number integer NOT NULL,
    seat_column integer NOT NULL,
    status text NOT NULL DEFAULT 'AVAILABLE',
    block_reason text,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT seats_bus_tour_fkey
        FOREIGN KEY (bus_id, tour_id) REFERENCES public.buses(id, tour_id) ON DELETE CASCADE,
    CONSTRAINT seats_bus_label_unique UNIQUE (bus_id, seat_label),
    CONSTRAINT seats_id_bus_tour_unique UNIQUE (id, bus_id, tour_id)
);

CREATE TABLE IF NOT EXISTS public.seat_assignments (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tour_id uuid NOT NULL REFERENCES public.tours(id) ON DELETE CASCADE,
    bus_id uuid NOT NULL,
    seat_id uuid NOT NULL,
    booking_id uuid NOT NULL,
    booking_passenger_id uuid NOT NULL,
    passenger_name text NOT NULL,
    family_id uuid,
    family_name text,
    payment_status text NOT NULL DEFAULT 'PENDING',
    assigned_by uuid NOT NULL DEFAULT auth.uid() REFERENCES auth.users(id) ON DELETE RESTRICT,
    assigned_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT seat_assignments_seat_fkey
        FOREIGN KEY (seat_id, bus_id, tour_id) REFERENCES public.seats(id, bus_id, tour_id) ON DELETE CASCADE,
    CONSTRAINT seat_assignments_booking_fkey
        FOREIGN KEY (booking_id, tour_id) REFERENCES public.bookings(id, tour_id) ON DELETE CASCADE,
    CONSTRAINT seat_assignments_passenger_fkey
        FOREIGN KEY (booking_passenger_id) REFERENCES public.booking_passengers(id) ON DELETE CASCADE,
    CONSTRAINT seat_assignments_bus_seat_unique UNIQUE (bus_id, seat_id),
    CONSTRAINT seat_assignments_tour_passenger_unique UNIQUE (tour_id, booking_passenger_id)
);

ALTER TABLE public.buses
    ADD COLUMN IF NOT EXISTS tour_id uuid REFERENCES public.tours(id) ON DELETE CASCADE,
    ADD COLUMN IF NOT EXISTS bus_number text,
    ADD COLUMN IF NOT EXISTS bus_name text NOT NULL DEFAULT 'Tour Coach',
    ADD COLUMN IF NOT EXISTS layout_type text NOT NULL DEFAULT '2+3',
    ADD COLUMN IF NOT EXISTS total_seats integer NOT NULL DEFAULT 56,
    ADD COLUMN IF NOT EXISTS driver_name text,
    ADD COLUMN IF NOT EXISTS created_at timestamptz NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS updated_at timestamptz NOT NULL DEFAULT now();

ALTER TABLE public.seats
    ADD COLUMN IF NOT EXISTS tour_id uuid REFERENCES public.tours(id) ON DELETE CASCADE,
    ADD COLUMN IF NOT EXISTS bus_id uuid,
    ADD COLUMN IF NOT EXISTS seat_label text,
    ADD COLUMN IF NOT EXISTS row_number integer NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS seat_column integer NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS status text NOT NULL DEFAULT 'AVAILABLE',
    ADD COLUMN IF NOT EXISTS block_reason text,
    ADD COLUMN IF NOT EXISTS created_at timestamptz NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS updated_at timestamptz NOT NULL DEFAULT now();

ALTER TABLE public.seat_assignments
    ADD COLUMN IF NOT EXISTS tour_id uuid REFERENCES public.tours(id) ON DELETE CASCADE,
    ADD COLUMN IF NOT EXISTS bus_id uuid,
    ADD COLUMN IF NOT EXISTS seat_id uuid,
    ADD COLUMN IF NOT EXISTS booking_id uuid,
    ADD COLUMN IF NOT EXISTS booking_passenger_id uuid,
    ADD COLUMN IF NOT EXISTS passenger_name text,
    ADD COLUMN IF NOT EXISTS family_id uuid,
    ADD COLUMN IF NOT EXISTS family_name text,
    ADD COLUMN IF NOT EXISTS payment_status text NOT NULL DEFAULT 'PENDING',
    ADD COLUMN IF NOT EXISTS assigned_by uuid REFERENCES auth.users(id) ON DELETE RESTRICT,
    ADD COLUMN IF NOT EXISTS assigned_at timestamptz NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS updated_at timestamptz NOT NULL DEFAULT now();

CREATE UNIQUE INDEX IF NOT EXISTS buses_tour_number_unique
    ON public.buses (tour_id, bus_number);
CREATE UNIQUE INDEX IF NOT EXISTS buses_id_tour_unique
    ON public.buses (id, tour_id);
CREATE UNIQUE INDEX IF NOT EXISTS seats_bus_label_unique
    ON public.seats (bus_id, seat_label);
CREATE UNIQUE INDEX IF NOT EXISTS seats_id_bus_tour_unique
    ON public.seats (id, bus_id, tour_id);
CREATE INDEX IF NOT EXISTS seats_bus_row_col_idx
    ON public.seats (bus_id, row_number, seat_column);
CREATE UNIQUE INDEX IF NOT EXISTS seat_assignments_bus_seat_unique
    ON public.seat_assignments (bus_id, seat_id);
CREATE UNIQUE INDEX IF NOT EXISTS seat_assignments_tour_passenger_unique
    ON public.seat_assignments (tour_id, booking_passenger_id);

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'buses_layout_type_check') THEN
        ALTER TABLE public.buses ADD CONSTRAINT buses_layout_type_check
            CHECK (layout_type IN ('2+3', '2+2'));
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'buses_total_seats_check') THEN
        ALTER TABLE public.buses ADD CONSTRAINT buses_total_seats_check
            CHECK (total_seats > 0);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'seats_status_check') THEN
        ALTER TABLE public.seats ADD CONSTRAINT seats_status_check
            CHECK (status IN ('AVAILABLE', 'RESERVED', 'OCCUPIED', 'BLOCKED'));
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'seat_assignments_payment_status_check') THEN
        ALTER TABLE public.seat_assignments ADD CONSTRAINT seat_assignments_payment_status_check
            CHECK (payment_status IN ('PENDING', 'PARTIAL', 'PAID'));
    END IF;
END
$$;

CREATE OR REPLACE FUNCTION public.yatra_is_seat_manager(target_tour_id uuid)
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
                  AND coalesce(membership.can_manage_seats, false)
              )
          )
    );
$$;

CREATE OR REPLACE FUNCTION public.yatra_can_view_tour_seats(target_tour_id uuid)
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
              lower(membership.role) IN ('super_admin', 'organizer', 'passenger')
              OR (
                  lower(membership.role) = 'team_member'
                  AND (
                      coalesce(membership.can_manage_seats, false)
                      OR 'seat_view' = ANY(membership.assigned_permissions)
                      OR 'seat_assign' = ANY(membership.assigned_permissions)
                  )
              )
          )
    );
$$;

REVOKE ALL ON FUNCTION public.yatra_is_seat_manager(uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.yatra_can_view_tour_seats(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.yatra_is_seat_manager(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.yatra_can_view_tour_seats(uuid) TO authenticated;

CREATE OR REPLACE FUNCTION public.yatra_audit_seat_assignment_change()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
DECLARE
    target_tour_id uuid;
    target_entity_id uuid;
    action_name text;
    old_payload jsonb;
    new_payload jsonb;
    old_seat_label text;
    new_seat_label text;
BEGIN
    IF TG_OP = 'INSERT' THEN
        target_tour_id := NEW.tour_id;
        target_entity_id := NEW.id;
        action_name := 'ASSIGN';
        SELECT seat_label INTO new_seat_label FROM public.seats WHERE id = NEW.seat_id;
        old_payload := NULL;
        new_payload := to_jsonb(NEW) || jsonb_build_object('seat_label', new_seat_label);
    ELSIF TG_OP = 'UPDATE' THEN
        target_tour_id := NEW.tour_id;
        target_entity_id := NEW.id;
        action_name := CASE WHEN OLD.seat_id IS DISTINCT FROM NEW.seat_id THEN 'REASSIGN' ELSE 'UPDATE' END;
        SELECT seat_label INTO old_seat_label FROM public.seats WHERE id = OLD.seat_id;
        SELECT seat_label INTO new_seat_label FROM public.seats WHERE id = NEW.seat_id;
        old_payload := to_jsonb(OLD) || jsonb_build_object('seat_label', old_seat_label);
        new_payload := to_jsonb(NEW) || jsonb_build_object('seat_label', new_seat_label);
    ELSE
        target_tour_id := OLD.tour_id;
        target_entity_id := OLD.id;
        action_name := 'UNASSIGN';
        SELECT seat_label INTO old_seat_label FROM public.seats WHERE id = OLD.seat_id;
        old_payload := to_jsonb(OLD) || jsonb_build_object('seat_label', old_seat_label);
        new_payload := NULL;
    END IF;

    INSERT INTO public.audit_logs (tour_id, entity_type, entity_id, action, actor_id, old_data, new_data)
    VALUES (target_tour_id, 'seat_assignment', target_entity_id, action_name, auth.uid(), old_payload, new_payload);

    RETURN COALESCE(NEW, OLD);
END;
$$;

DROP TRIGGER IF EXISTS seat_assignments_audit_trigger ON public.seat_assignments;
CREATE TRIGGER seat_assignments_audit_trigger
AFTER INSERT OR UPDATE OR DELETE ON public.seat_assignments
FOR EACH ROW EXECUTE FUNCTION public.yatra_audit_seat_assignment_change();

CREATE OR REPLACE FUNCTION public.yatra_audit_seat_block_change()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
BEGIN
    IF OLD.status IS DISTINCT FROM NEW.status AND
       (OLD.status = 'BLOCKED' OR NEW.status = 'BLOCKED') THEN
        INSERT INTO public.audit_logs (tour_id, entity_type, entity_id, action, actor_id, old_data, new_data)
        VALUES (
            NEW.tour_id,
            'seat',
            NEW.id,
            CASE WHEN NEW.status = 'BLOCKED' THEN 'BLOCK' ELSE 'UNBLOCK' END,
            auth.uid(),
            to_jsonb(OLD),
            to_jsonb(NEW)
        );
    END IF;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS seats_block_audit_trigger ON public.seats;
CREATE TRIGGER seats_block_audit_trigger
AFTER UPDATE OF status, block_reason ON public.seats
FOR EACH ROW EXECUTE FUNCTION public.yatra_audit_seat_block_change();

CREATE OR REPLACE FUNCTION public.assign_or_reassign_seat(
    p_tour_id uuid,
    p_bus_id uuid,
    p_target_seat_id uuid,
    p_booking_passenger_id uuid DEFAULT NULL,
    p_source_seat_id uuid DEFAULT NULL
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
DECLARE
    v_source_seat public.seats%ROWTYPE;
    v_target_seat public.seats%ROWTYPE;
    v_source_assign public.seat_assignments%ROWTYPE;
    v_target_assign public.seat_assignments%ROWTYPE;
    v_passenger public.booking_passengers%ROWTYPE;
    v_booking public.bookings%ROWTYPE;
    v_family_name text;
    v_seat_status text;
BEGIN
    IF NOT public.yatra_is_seat_manager(p_tour_id) THEN
        RAISE EXCEPTION 'Unauthorized: seat management permission required for this tour';
    END IF;

    SELECT * INTO v_target_seat
    FROM public.seats
    WHERE id = p_target_seat_id AND bus_id = p_bus_id AND tour_id = p_tour_id
    FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Target seat not found for tour and bus';
    END IF;

    IF v_target_seat.status = 'BLOCKED' THEN
        RAISE EXCEPTION 'Target seat % is blocked', v_target_seat.seat_label;
    END IF;

    IF p_source_seat_id IS NOT NULL THEN
        IF p_source_seat_id = p_target_seat_id THEN
            RAISE EXCEPTION 'Source and target seats must differ';
        END IF;

        SELECT * INTO v_source_seat
        FROM public.seats
        WHERE id = p_source_seat_id AND bus_id = p_bus_id AND tour_id = p_tour_id
        FOR UPDATE;

        IF NOT FOUND THEN
            RAISE EXCEPTION 'Source seat not found for tour and bus';
        END IF;

        SELECT * INTO v_source_assign
        FROM public.seat_assignments
        WHERE seat_id = p_source_seat_id AND bus_id = p_bus_id AND tour_id = p_tour_id
        FOR UPDATE;

        IF NOT FOUND THEN
            RAISE EXCEPTION 'Source seat % has no passenger assignment', v_source_seat.seat_label;
        END IF;

        SELECT * INTO v_target_assign
        FROM public.seat_assignments
        WHERE seat_id = p_target_seat_id AND bus_id = p_bus_id AND tour_id = p_tour_id
        FOR UPDATE;

        IF NOT FOUND THEN
            -- Move to available seat while preserving RESERVED/OCCUPIED status based on payment_status
            v_seat_status := CASE WHEN v_source_assign.payment_status = 'PAID' THEN 'OCCUPIED' ELSE 'RESERVED' END;
            UPDATE public.seat_assignments
               SET seat_id = p_target_seat_id,
                   updated_at = now()
             WHERE id = v_source_assign.id;

            UPDATE public.seats
               SET status = 'AVAILABLE', updated_at = now()
             WHERE id = p_source_seat_id;

            UPDATE public.seats
               SET status = v_seat_status, block_reason = NULL, updated_at = now()
             WHERE id = p_target_seat_id;
        ELSE
            -- Atomic swap without unique-constraint collision using temporary removal/re-insert or deferred swap
            DELETE FROM public.seat_assignments WHERE id IN (v_source_assign.id, v_target_assign.id);

            INSERT INTO public.seat_assignments (
                id, tour_id, bus_id, seat_id, booking_id, booking_passenger_id,
                passenger_name, family_id, family_name, payment_status, assigned_by
            ) VALUES (
                v_source_assign.id, p_tour_id, p_bus_id, p_target_seat_id, v_source_assign.booking_id,
                v_source_assign.booking_passenger_id, v_source_assign.passenger_name,
                v_source_assign.family_id, v_source_assign.family_name, v_source_assign.payment_status, auth.uid()
            ), (
                v_target_assign.id, p_tour_id, p_bus_id, p_source_seat_id, v_target_assign.booking_id,
                v_target_assign.booking_passenger_id, v_target_assign.passenger_name,
                v_target_assign.family_id, v_target_assign.family_name, v_target_assign.payment_status, auth.uid()
            );

            UPDATE public.seats
               SET status = CASE WHEN v_target_assign.payment_status = 'PAID' THEN 'OCCUPIED' ELSE 'RESERVED' END,
                   updated_at = now()
             WHERE id = p_source_seat_id;

            UPDATE public.seats
               SET status = CASE WHEN v_source_assign.payment_status = 'PAID' THEN 'OCCUPIED' ELSE 'RESERVED' END,
                   updated_at = now()
             WHERE id = p_target_seat_id;
        END IF;
        RETURN;
    END IF;

    -- Single assignment of an unassigned passenger to an AVAILABLE seat
    IF p_booking_passenger_id IS NULL THEN
        RAISE EXCEPTION 'booking_passenger_id or source_seat_id is required';
    END IF;

    IF v_target_seat.status <> 'AVAILABLE' THEN
        RAISE EXCEPTION 'Seat % is not available', v_target_seat.seat_label;
    END IF;

    SELECT * INTO v_passenger
    FROM public.booking_passengers
    WHERE id = p_booking_passenger_id AND tour_id = p_tour_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Passenger does not belong to this tour';
    END IF;

    SELECT * INTO v_booking
    FROM public.bookings
    WHERE id = v_passenger.booking_id AND tour_id = p_tour_id;

    SELECT family_name INTO v_family_name
    FROM public.families
    WHERE id = v_booking.family_id AND tour_id = p_tour_id;

    v_seat_status := CASE WHEN v_booking.payment_status = 'PAID' THEN 'OCCUPIED' ELSE 'RESERVED' END;

    INSERT INTO public.seat_assignments (
        tour_id, bus_id, seat_id, booking_id, booking_passenger_id,
        passenger_name, family_id, family_name, payment_status, assigned_by
    ) VALUES (
        p_tour_id, p_bus_id, p_target_seat_id, v_booking.id, v_passenger.id,
        v_passenger.passenger_name, v_booking.family_id, v_family_name, v_booking.payment_status, auth.uid()
    );

    UPDATE public.seats
       SET status = v_seat_status, block_reason = NULL, updated_at = now()
     WHERE id = p_target_seat_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.bulk_assign_family_seats(
    p_tour_id uuid,
    p_bus_id uuid,
    p_seat_ids uuid[],
    p_booking_passenger_ids uuid[]
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
DECLARE
    idx integer;
BEGIN
    IF NOT public.yatra_is_seat_manager(p_tour_id) THEN
        RAISE EXCEPTION 'Unauthorized: seat management permission required for this tour';
    END IF;
    IF array_length(p_seat_ids, 1) IS NULL OR
       array_length(p_seat_ids, 1) <> array_length(p_booking_passenger_ids, 1) THEN
        RAISE EXCEPTION 'Seat count must match passenger count for bulk family assignment';
    END IF;

    FOR idx IN 1..array_length(p_seat_ids, 1) LOOP
        PERFORM public.assign_or_reassign_seat(
            p_tour_id => p_tour_id,
            p_bus_id => p_bus_id,
            p_target_seat_id => p_seat_ids[idx],
            p_booking_passenger_id => p_booking_passenger_ids[idx],
            p_source_seat_id => NULL
        );
    END LOOP;
END;
$$;

CREATE OR REPLACE FUNCTION public.set_seat_blocked(
    p_tour_id uuid,
    p_bus_id uuid,
    p_seat_id uuid,
    p_blocked boolean,
    p_reason text DEFAULT NULL
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
DECLARE
    v_seat public.seats%ROWTYPE;
BEGIN
    IF NOT public.yatra_is_seat_manager(p_tour_id) THEN
        RAISE EXCEPTION 'Unauthorized: seat management permission required for this tour';
    END IF;

    SELECT * INTO v_seat
    FROM public.seats
    WHERE id = p_seat_id AND bus_id = p_bus_id AND tour_id = p_tour_id
    FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Seat not found for this tour and bus';
    END IF;

    IF p_blocked THEN
        IF v_seat.status IN ('RESERVED', 'OCCUPIED') THEN
            RAISE EXCEPTION 'Cannot block assigned seat %; reassign passenger first', v_seat.seat_label;
        END IF;
        UPDATE public.seats
           SET status = 'BLOCKED',
               block_reason = coalesce(nullif(trim(p_reason), ''), 'Staff Reserve'),
               updated_at = now()
         WHERE id = p_seat_id;
    ELSE
        IF v_seat.status <> 'BLOCKED' THEN
            RAISE EXCEPTION 'Seat % is not currently blocked', v_seat.seat_label;
        END IF;
        UPDATE public.seats
           SET status = 'AVAILABLE',
               block_reason = NULL,
               updated_at = now()
         WHERE id = p_seat_id;
    END IF;
END;
$$;

REVOKE ALL ON FUNCTION public.assign_or_reassign_seat(uuid, uuid, uuid, uuid, uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.bulk_assign_family_seats(uuid, uuid, uuid[], uuid[]) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.set_seat_blocked(uuid, uuid, uuid, boolean, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.assign_or_reassign_seat(uuid, uuid, uuid, uuid, uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.bulk_assign_family_seats(uuid, uuid, uuid[], uuid[]) TO authenticated;
GRANT EXECUTE ON FUNCTION public.set_seat_blocked(uuid, uuid, uuid, boolean, text) TO authenticated;

ALTER TABLE public.buses ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.seats ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.seat_assignments ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS buses_select_tour_scoped ON public.buses;
CREATE POLICY buses_select_tour_scoped
ON public.buses FOR SELECT TO authenticated
USING (public.yatra_can_view_tour_seats(tour_id));

DROP POLICY IF EXISTS buses_manage_seat_admin ON public.buses;
CREATE POLICY buses_manage_seat_admin
ON public.buses FOR ALL TO authenticated
USING (public.yatra_is_seat_manager(tour_id))
WITH CHECK (public.yatra_is_seat_manager(tour_id));

DROP POLICY IF EXISTS seats_select_tour_scoped ON public.seats;
CREATE POLICY seats_select_tour_scoped
ON public.seats FOR SELECT TO authenticated
USING (public.yatra_can_view_tour_seats(tour_id));

DROP POLICY IF EXISTS seats_manage_seat_admin ON public.seats;
CREATE POLICY seats_manage_seat_admin
ON public.seats FOR ALL TO authenticated
USING (public.yatra_is_seat_manager(tour_id))
WITH CHECK (public.yatra_is_seat_manager(tour_id));

DROP POLICY IF EXISTS seat_assignments_select_authorized ON public.seat_assignments;
CREATE POLICY seat_assignments_select_authorized
ON public.seat_assignments FOR SELECT TO authenticated
USING (
    public.yatra_is_seat_manager(tour_id)
    OR public.yatra_is_approved_booking_passenger(booking_id)
);

DROP POLICY IF EXISTS seat_assignments_manage_seat_admin ON public.seat_assignments;
CREATE POLICY seat_assignments_manage_seat_admin
ON public.seat_assignments FOR ALL TO authenticated
USING (public.yatra_is_seat_manager(tour_id))
WITH CHECK (public.yatra_is_seat_manager(tour_id));
