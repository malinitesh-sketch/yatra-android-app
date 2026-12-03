-- Phase 7: tour-scoped bus tracking and opt-in passenger locations.

CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE TABLE IF NOT EXISTS public.location_sessions (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tour_id uuid NOT NULL REFERENCES public.tours(id) ON DELETE CASCADE,
    subject_type text NOT NULL,
    owner_user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    bus_id uuid,
    bus_number text,
    passenger_id uuid REFERENCES auth.users(id) ON DELETE CASCADE,
    sharing_enabled boolean NOT NULL DEFAULT false,
    approved_viewer_ids uuid[] NOT NULL DEFAULT '{}',
    starts_at timestamptz NOT NULL,
    ends_at timestamptz NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT location_sessions_subject_type_check CHECK (subject_type IN ('bus', 'passenger')),
    CONSTRAINT location_sessions_window_check CHECK (ends_at > starts_at),
    CONSTRAINT location_sessions_subject_check CHECK (
        (subject_type = 'bus' AND bus_number IS NOT NULL AND passenger_id IS NULL)
        OR
        (subject_type = 'passenger' AND passenger_id IS NOT NULL
            AND passenger_id = owner_user_id AND bus_id IS NULL)
    )
);

ALTER TABLE public.location_sessions
    ADD COLUMN IF NOT EXISTS tour_id uuid REFERENCES public.tours(id) ON DELETE CASCADE,
    ADD COLUMN IF NOT EXISTS subject_type text NOT NULL DEFAULT 'bus',
    ADD COLUMN IF NOT EXISTS owner_user_id uuid REFERENCES auth.users(id) ON DELETE CASCADE,
    ADD COLUMN IF NOT EXISTS bus_id uuid,
    ADD COLUMN IF NOT EXISTS bus_number text,
    ADD COLUMN IF NOT EXISTS passenger_id uuid REFERENCES auth.users(id) ON DELETE CASCADE,
    ADD COLUMN IF NOT EXISTS sharing_enabled boolean NOT NULL DEFAULT false,
    ADD COLUMN IF NOT EXISTS approved_viewer_ids uuid[] NOT NULL DEFAULT '{}',
    ADD COLUMN IF NOT EXISTS starts_at timestamptz NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS ends_at timestamptz NOT NULL DEFAULT (now() + interval '1 day'),
    ADD COLUMN IF NOT EXISTS created_at timestamptz NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS updated_at timestamptz NOT NULL DEFAULT now();

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'location_sessions_subject_type_check') THEN
        ALTER TABLE public.location_sessions
            ADD CONSTRAINT location_sessions_subject_type_check
            CHECK (subject_type IN ('bus', 'passenger'));
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'location_sessions_window_check') THEN
        ALTER TABLE public.location_sessions
            ADD CONSTRAINT location_sessions_window_check CHECK (ends_at > starts_at);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'location_sessions_subject_check') THEN
        ALTER TABLE public.location_sessions
            ADD CONSTRAINT location_sessions_subject_check CHECK (
                (subject_type = 'bus' AND bus_number IS NOT NULL AND passenger_id IS NULL)
                OR
                (subject_type = 'passenger' AND passenger_id IS NOT NULL
                    AND passenger_id = owner_user_id AND bus_id IS NULL)
            );
    END IF;
END
$$;

CREATE TABLE IF NOT EXISTS public.location_updates (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id uuid NOT NULL REFERENCES public.location_sessions(id) ON DELETE CASCADE,
    tour_id uuid NOT NULL REFERENCES public.tours(id) ON DELETE CASCADE,
    latitude double precision NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude double precision NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    speed_kph double precision CHECK (speed_kph IS NULL OR speed_kph >= 0),
    recorded_at timestamptz NOT NULL DEFAULT now(),
    created_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.location_updates
    ADD COLUMN IF NOT EXISTS session_id uuid REFERENCES public.location_sessions(id) ON DELETE CASCADE,
    ADD COLUMN IF NOT EXISTS tour_id uuid REFERENCES public.tours(id) ON DELETE CASCADE,
    ADD COLUMN IF NOT EXISTS latitude double precision,
    ADD COLUMN IF NOT EXISTS longitude double precision,
    ADD COLUMN IF NOT EXISTS speed_kph double precision,
    ADD COLUMN IF NOT EXISTS recorded_at timestamptz NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS created_at timestamptz NOT NULL DEFAULT now();

CREATE INDEX IF NOT EXISTS location_sessions_tour_subject_idx
    ON public.location_sessions (tour_id, subject_type, sharing_enabled);
CREATE INDEX IF NOT EXISTS location_updates_tour_recorded_idx
    ON public.location_updates (tour_id, recorded_at DESC);
CREATE INDEX IF NOT EXISTS location_updates_session_recorded_idx
    ON public.location_updates (session_id, recorded_at DESC);

CREATE OR REPLACE FUNCTION public.yatra_is_approved_tour_member(target_tour_id uuid)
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
    );
$$;

CREATE OR REPLACE FUNCTION public.yatra_can_view_passenger_location(
    target_tour_id uuid,
    target_passenger_id uuid,
    target_approved_viewer_ids uuid[]
)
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
              membership.user_id = target_passenger_id
              OR (
                  lower(membership.role) IN ('super_admin', 'organizer')
              )
              OR (
                  lower(membership.role) = 'team_member'
                  AND (
                      'passenger_view' = ANY(membership.assigned_permissions)
                      OR 'location_view' = ANY(membership.assigned_permissions)
                  )
              )
              OR (
                  lower(membership.role) = 'family_viewer'
                  AND auth.uid() = ANY(target_approved_viewer_ids)
              )
          )
    );
$$;

CREATE OR REPLACE FUNCTION public.yatra_can_manage_location_session(
    target_tour_id uuid,
    target_subject_type text,
    target_owner_user_id uuid,
    target_bus_number text
)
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
              (
                  target_subject_type = 'passenger'
                  AND target_owner_user_id = auth.uid()
                  AND lower(membership.role) = 'passenger'
              )
              OR (
                  target_subject_type = 'bus'
                  AND lower(membership.role) = 'driver'
                  AND target_bus_number = membership.assigned_bus_number
              )
          )
    );
$$;

REVOKE ALL ON FUNCTION public.yatra_is_approved_tour_member(uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.yatra_can_view_passenger_location(uuid, uuid, uuid[]) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.yatra_can_manage_location_session(uuid, text, uuid, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.yatra_is_approved_tour_member(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.yatra_can_view_passenger_location(uuid, uuid, uuid[]) TO authenticated;
GRANT EXECUTE ON FUNCTION public.yatra_can_manage_location_session(uuid, text, uuid, text) TO authenticated;

ALTER TABLE public.location_sessions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.location_updates ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS location_sessions_read_tour ON public.location_sessions;
CREATE POLICY location_sessions_read_tour
    ON public.location_sessions FOR SELECT TO authenticated
    USING (
        (
            subject_type = 'bus'
            AND public.yatra_is_approved_tour_member(tour_id)
        )
        OR
        (
            subject_type = 'passenger'
            AND sharing_enabled
            AND now() >= starts_at
            AND now() < ends_at
            AND public.yatra_can_view_passenger_location(tour_id, passenger_id, approved_viewer_ids)
        )
    );

DROP POLICY IF EXISTS location_sessions_insert_owner ON public.location_sessions;
CREATE POLICY location_sessions_insert_owner
    ON public.location_sessions FOR INSERT TO authenticated
    WITH CHECK (
        owner_user_id = auth.uid()
        AND public.yatra_can_manage_location_session(tour_id, subject_type, owner_user_id, bus_number)
    );

DROP POLICY IF EXISTS location_sessions_update_owner ON public.location_sessions;
CREATE POLICY location_sessions_update_owner
    ON public.location_sessions FOR UPDATE TO authenticated
    USING (
        owner_user_id = auth.uid()
        AND public.yatra_can_manage_location_session(tour_id, subject_type, owner_user_id, bus_number)
    )
    WITH CHECK (
        owner_user_id = auth.uid()
        AND public.yatra_can_manage_location_session(tour_id, subject_type, owner_user_id, bus_number)
    );

DROP POLICY IF EXISTS location_updates_read_tour ON public.location_updates;
CREATE POLICY location_updates_read_tour
    ON public.location_updates FOR SELECT TO authenticated
    USING (
        EXISTS (
            SELECT 1
            FROM public.location_sessions session
            WHERE session.id = session_id
              AND session.tour_id = location_updates.tour_id
              AND (
                  (
                      session.subject_type = 'bus'
                      AND public.yatra_is_approved_tour_member(session.tour_id)
                  )
                  OR
                  (
                      session.subject_type = 'passenger'
                      AND session.sharing_enabled
                      AND now() >= session.starts_at
                      AND now() < session.ends_at
                      AND public.yatra_can_view_passenger_location(
                          session.tour_id,
                          session.passenger_id,
                          session.approved_viewer_ids
                      )
                  )
              )
        )
    );

DROP POLICY IF EXISTS location_updates_insert_owner ON public.location_updates;
CREATE POLICY location_updates_insert_owner
    ON public.location_updates FOR INSERT TO authenticated
    WITH CHECK (
        EXISTS (
            SELECT 1
            FROM public.location_sessions session
            WHERE session.id = session_id
              AND session.tour_id = location_updates.tour_id
              AND session.sharing_enabled
              AND now() >= session.starts_at
              AND now() < session.ends_at
              AND public.yatra_can_manage_location_session(
                  session.tour_id,
                  session.subject_type,
                  session.owner_user_id,
                  session.bus_number
              )
        )
    );

GRANT SELECT, INSERT, UPDATE ON public.location_sessions TO authenticated;
GRANT SELECT, INSERT ON public.location_updates TO authenticated;
