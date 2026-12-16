package com.example.mh4ueditor.core;

/** Galat validasi data; pesan ditulis dalam bahasa Indonesia dan aman ditampilkan langsung ke pengguna. */
public class ValidationException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public ValidationException(String message) { super(message); }
}
