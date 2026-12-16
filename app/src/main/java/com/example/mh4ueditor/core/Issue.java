package com.example.mh4ueditor.core;

/** Temuan validasi. {@code code} unik per masalah (mis. "EQUIP:12:TYPE") dan dipakai untuk membandingkan dengan save asli. */
public final class Issue {
    public enum Severity { ERROR, WARNING }

    public final Severity severity;
    public final String code;
    public final String message;

    public Issue(Severity severity, String code, String message) {
        this.severity = severity;
        this.code = code;
        this.message = message;
    }

    @Override
    public String toString() { return (severity == Severity.ERROR ? "[GALAT] " : "[PERINGATAN] ") + message; }
}
