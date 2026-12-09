package com.sitespend.user;

public enum Role {
    /** Created the company; manages the team and can do everything finance can. */
    OWNER,
    /** Creates projects and reviews expenses. */
    FINANCE,
    /** Logs expenses and receipts from the field. */
    SITE_MANAGER
}
