package com.example.claims.model;

import java.util.Locale;

/** Set by the upload form, not by the model. An officer still has to open the files. */
public enum DocumentType {
    PHOTOS, POLICE_REPORT, VEHICLE_REGISTRATION, OTHER;

    public String label() {
        return name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}
