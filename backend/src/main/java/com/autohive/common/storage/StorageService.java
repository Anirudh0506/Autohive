package com.autohive.common.storage;

import java.time.Duration;
import java.util.Optional;

/**
 * Object storage port. PUBLIC holds images that are safe to show to anyone; PRIVATE holds identity, licence and
 * ownership documents which are only ever served through short-lived signed URLs after an authorisation check.
 */
public interface StorageService {

    enum Bucket { PUBLIC, PRIVATE }

    record PresignedUpload(String url, String key, String contentType, long contentLength, long expiresInSeconds) {}

    record ObjectInfo(long size, String contentType) {}

    PresignedUpload presignUpload(Bucket bucket, String key, String contentType, long contentLength);

    Optional<ObjectInfo> stat(Bucket bucket, String key);

    /** First {@code n} bytes of the object, for content sniffing. */
    byte[] readPrefix(Bucket bucket, String key, int n);

    void delete(Bucket bucket, String key);

    /** Permanent URL for an object in the PUBLIC bucket. */
    String publicUrl(String key);

    /** Short-lived signed download URL (use for PRIVATE objects). */
    String presignDownload(Bucket bucket, String key, Duration ttl);
}
