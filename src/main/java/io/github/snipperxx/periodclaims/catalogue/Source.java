package io.github.snipperxx.periodclaims.catalogue;

/** An imported table with its credit line. */
public record Source(String id, String title, String label, String citation, String url, String license,
        String fileName, String sha256, long rows) {
}
