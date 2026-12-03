package com.yatra.app.permissions

/**
 * Granular tour-scoped permissions in YATRA.
 *
 * Client-side checks mirror intended authorization rules for UI visibility and navigation,
 * while authoritative enforcement MUST live in Supabase PostgreSQL Row Level Security (RLS).
 */
enum class Permission(
    val wireValue: String,
    val title: String,
    val category: String,
) {
    TOUR_VIEW("tour_view", "View tour details", "Tour"),
    TOUR_EDIT("tour_edit", "Edit tour settings", "Tour"),
    PASSENGER_VIEW("passenger_view", "View passenger records", "Passengers"),
    PASSENGER_EDIT("passenger_edit", "Manage passengers", "Passengers"),
    SEAT_VIEW("seat_view", "View seat map", "Seats"),
    SEAT_ASSIGN("seat_assign", "Assign or change seats", "Seats"),
    PAYMENT_VIEW("payment_view", "View payments", "Payments"),
    PAYMENT_RECORD("payment_record", "Record payments", "Payments"),
    BUS_VIEW("bus_view", "View bus details", "Fleet"),
    BUS_EDIT("bus_edit", "Manage buses", "Fleet"),
    ROUTE_VIEW("route_view", "View route & itinerary", "Route"),
    ROUTE_UPDATE("route_update", "Update route stops", "Route"),
    LOCATION_VIEW("location_view", "View live location", "Tracking"),
    LOCATION_SHARE("location_share", "Share live location", "Tracking"),
    ALERT_VIEW("alert_view", "View announcements & alerts", "Alerts"),
    ALERT_SEND("alert_send", "Send announcements & alerts", "Alerts"),
    TEAM_MANAGE("team_manage", "Manage team & permissions", "Administration"),
    REPORT_VIEW("report_view", "View tour reports", "Reports");

    companion object {
        fun fromWireValue(raw: String?): Permission? {
            if (raw.isNullOrBlank()) return null
            val normalized = raw.trim().lowercase()
            return entries.firstOrNull {
                it.wireValue == normalized || it.name.lowercase() == normalized
            }
        }
    }
}
