package com.autohive.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Object storage settings. {@code endpoint} is how the backend reaches storage (e.g. http://minio:9000 in compose);
 * {@code publicEndpoint} is how the browser reaches it (used only for presigned URLs). Blank endpoint means real AWS S3.
 */
@ConfigurationProperties(prefix = "autohive.storage")
public record StorageProperties(
        String endpoint,
        String publicEndpoint,
        @DefaultValue("ap-south-1") String region,
        String accessKey,
        String secretKey,
        @DefaultValue("true") boolean pathStyle,
        @DefaultValue("autohive-public") String publicBucket,
        @DefaultValue("autohive-private") String privateBucket,
        String publicBaseUrl,
        @DefaultValue("PT10M") Duration uploadUrlTtl) {}
