package com.yatra.app.roles

/**
 * Tour-scoped user roles in YATRA.
 *
 * A user may hold different roles across different tours via [com.yatra.app.tourselection.TourMembership].
 * Never grant privileges from a single permanent global role.
 */
enum class UserRole(
    val wireValue: String,
    val displayName: String,
    val shortLabel: String,
    val description: String,
) {
    SUPER_ADMIN(
        wireValue = "super_admin",
        displayName = "Super Admin / Organizer",
        shortLabel = "Organizer",
        description = "Full authorized management for the assigned tour.",
    ),
    TEAM_MEMBER(
        wireValue = "team_member",
        displayName = "Tour Team Member",
        shortLabel = "Team",
        description = "Scoped coordination based on permissions assigned by the organizer.",
    ),
    DRIVER(
        wireValue = "driver",
        displayName = "Bus Driver",
        shortLabel = "Driver",
        description = "Assigned bus, trip controls, route progress, and bus location sharing.",
    ),
    PASSENGER(
        wireValue = "passenger",
        displayName = "Passenger",
        shortLabel = "Passenger",
        description = "Personal booking, seat details, itinerary, alerts, and optional location sharing.",
    ),
    FAMILY_VIEWER(
        wireValue = "family_viewer",
        displayName = "Family Viewer",
        shortLabel = "Family",
        description = "Read-only approved tour updates, live bus location, and emergency alerts.",
    );

    companion object {
        /**
         * Parses a backend role string safely. Returns null for unknown/unrecognized values
         * so callers fail closed instead of defaulting to a privileged role.
         */
        fun fromWireValue(raw: String?): UserRole? {
            if (raw.isNullOrBlank()) return null
            val normalized = raw.trim().lowercase()
            return entries.firstOrNull {
                it.wireValue == normalized || it.name.lowercase() == normalized
            }
        }
    }
}
