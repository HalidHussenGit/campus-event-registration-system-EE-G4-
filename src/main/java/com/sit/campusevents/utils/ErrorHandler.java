package com.sit.campusevents.utils;

import java.net.ConnectException;
import java.sql.SQLException;
import java.sql.SQLNonTransientConnectionException;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Translates technical/SQL exceptions into safe user-facing messages while logging diagnostics.
 */
public final class ErrorHandler {

    private static final Logger LOGGER = Logger.getLogger(ErrorHandler.class.getName());

    private ErrorHandler() {
    }

    public static void log(String context, Throwable ex) {
        if (ex instanceof SQLException sqlEx) {
            LOGGER.log(Level.WARNING,
                    context + " [SQLState=" + sqlEx.getSQLState() + ", ErrorCode=" + sqlEx.getErrorCode() + "]",
                    ex);
        } else {
            LOGGER.log(Level.WARNING, context, ex);
        }
    }

    public static String toUserMessage(Throwable ex, String fallbackAction) {
        if (ex == null) {
            return fallbackAction + " could not be completed.";
        }
        if (ex instanceof IllegalArgumentException
                || ex instanceof IllegalStateException
                || ex instanceof SecurityException) {
            String msg = ex.getMessage();
            if (msg != null && !msg.isBlank() && !looksLikeRawSql(msg)) {
                return msg;
            }
            return fallbackAction + " validation failed.";
        }

        if (ex instanceof SQLException sqlEx) {
            log(fallbackAction, sqlEx);
            return translateSqlException(sqlEx, fallbackAction);
        }

        if (hasCause(ex, ConnectException.class) || hasCause(ex, SQLNonTransientConnectionException.class)) {
            log(fallbackAction, ex);
            return "Unable to connect to the database server. Please verify MySQL is running and try again.";
        }

        log(fallbackAction, ex);
        return fallbackAction + " could not be completed due to an unexpected error.";
    }

    private static String translateSqlException(SQLException sqlEx, String fallbackAction) {
        String state = sqlEx.getSQLState() != null ? sqlEx.getSQLState() : "";
        int code = sqlEx.getErrorCode();
        String msg = sqlEx.getMessage() != null ? sqlEx.getMessage().toLowerCase(Locale.ROOT) : "";

        if (state.startsWith("08")
                || sqlEx instanceof SQLNonTransientConnectionException
                || msg.contains("communications link")
                || msg.contains("connection refused")
                || msg.contains("access denied for user")) {
            return "Unable to connect to the database server. Please verify MySQL is running and check your configuration.";
        }

        if (code == 1146 || "42S02".equals(state)) {
            return "Required database tables are not initialized. Please run the schema migrations first.";
        }

        if (code == 1062 || "23000".equals(state)) {
            if (msg.contains("uq_event_attendee_email") || msg.contains("uq_user_event")) {
                return "You already have an active registration for this event.";
            }
            if (msg.contains("uq_event_ticket")) {
                return "A ticket type with this name already exists for this event.";
            }
            if (msg.contains("uq_event_guest_email")) {
                return "A guest with this email address is already invited to this event.";
            }
            if (msg.contains("email")) {
                return "An account with this email address already exists.";
            }
            if (msg.contains("institutional_id")) {
                return "This institutional ID is already registered.";
            }
            if (msg.contains("uq_single_admin")) {
                return "An administrator account already exists.";
            }
            if (code == 1451 || code == 1452 || msg.contains("foreign key constraint fails")) {
                return "This operation references a missing record or is linked to existing data.";
            }
            return "This record duplicates an existing entry and could not be saved.";
        }

        if (code == 3819) {
            return "One or more entered values fall outside valid limits (such as date order or positive capacity).";
        }

        return fallbackAction + " could not be completed due to a database error. Please try again.";
    }

    private static boolean looksLikeRawSql(String msg) {
        String lower = msg.toLowerCase(Locale.ROOT);
        return lower.contains("select ") && lower.contains(" from ")
                || lower.contains("insert into ")
                || lower.contains("update ") && lower.contains(" set ")
                || lower.contains("sqlsyntaxerrorexception");
    }

    private static boolean hasCause(Throwable ex, Class<? extends Throwable> type) {
        Throwable cur = ex;
        while (cur != null) {
            if (type.isInstance(cur)) {
                return true;
            }
            cur = cur.getCause();
        }
        return false;
    }
}
