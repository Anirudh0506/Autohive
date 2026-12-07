package com.autohive.common.storage;

import com.autohive.config.StorageProperties;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.Optional;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.ResponseTransformer;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

/** S3-compatible implementation (AWS S3 in cloud, MinIO locally). */
@Service
public class S3StorageService implements StorageService {

    private final StorageProperties props;
    private final S3Client s3;
    private final S3Presigner presigner;

    public S3StorageService(StorageProperties props) {
        this.props = props;
        Region region = Region.of(props.region());
        AwsCredentialsProvider creds = credentials(props);
        S3Configuration s3cfg = S3Configuration.builder().pathStyleAccessEnabled(props.pathStyle()).build();

        var clientBuilder = S3Client.builder().region(region).credentialsProvider(creds).serviceConfiguration(s3cfg);
        if (notBlank(props.endpoint())) {
            clientBuilder.endpointOverride(URI.create(props.endpoint()));
        }
        this.s3 = clientBuilder.build();

        String presignEndpoint = notBlank(props.publicEndpoint()) ? props.publicEndpoint() : props.endpoint();
        var presignerBuilder = S3Presigner.builder().region(region).credentialsProvider(creds).serviceConfiguration(s3cfg);
        if (notBlank(presignEndpoint)) {
            presignerBuilder.endpointOverride(URI.create(presignEndpoint));
        }
        this.presigner = presignerBuilder.build();
    }

    private static AwsCredentialsProvider credentials(StorageProperties p) {
        if (notBlank(p.accessKey()) && notBlank(p.secretKey())) {
            return StaticCredentialsProvider.create(AwsBasicCredentials.create(p.accessKey(), p.secretKey()));
        }
        return DefaultCredentialsProvider.create(); // IAM role etc. in AWS
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    private String bucketName(Bucket b) {
        return b == Bucket.PUBLIC ? props.publicBucket() : props.privateBucket();
    }

    @Override
    public PresignedUpload presignUpload(Bucket bucket, String key, String contentType, long contentLength) {
        PutObjectRequest put = PutObjectRequest.builder()
                .bucket(bucketName(bucket))
                .key(key)
                .contentType(contentType)
                .contentLength(contentLength)
                .build();
        var presigned = presigner.presignPutObject(PutObjectPresignRequest.builder()
                .signatureDuration(props.uploadUrlTtl())
                .putObjectRequest(put)
                .build());
        return new PresignedUpload(
                presigned.url().toString(), key, contentType, contentLength, props.uploadUrlTtl().toSeconds());
    }

    @Override
    public Optional<ObjectInfo> stat(Bucket bucket, String key) {
        try {
            var head = s3.headObject(
                    HeadObjectRequest.builder().bucket(bucketName(bucket)).key(key).build());
            return Optional.of(new ObjectInfo(head.contentLength(), head.contentType()));
        } catch (NoSuchKeyException e) {
            return Optional.empty();
        } catch (software.amazon.awssdk.services.s3.model.S3Exception e) {
            if (e.statusCode() == 404) {
                return Optional.empty();
            }
            throw e;
        }
    }

    @Override
    public byte[] readPrefix(Bucket bucket, String key, int n) {
        var req = GetObjectRequest.builder()
                .bucket(bucketName(bucket))
                .key(key)
                .range("bytes=0-" + (n - 1))
                .build();
        try (var in = s3.getObject(req, ResponseTransformer.toInputStream())) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new IllegalStateException("Could not read object", e);
        }
    }

    @Override
    public void delete(Bucket bucket, String key) {
        s3.deleteObject(DeleteObjectRequest.builder().bucket(bucketName(bucket)).key(key).build());
    }

    @Override
    public String publicUrl(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        String base = props.publicBaseUrl();
        return (base.endsWith("/") ? base : base + "/") + key;
    }

    @Override
    public String presignDownload(Bucket bucket, String key, Duration ttl) {
        var get = GetObjectRequest.builder().bucket(bucketName(bucket)).key(key).build();
        return presigner
                .presignGetObject(GetObjectPresignRequest.builder()
                        .signatureDuration(ttl)
                        .getObjectRequest(get)
                        .build())
                .url()
                .toString();
    }
}
