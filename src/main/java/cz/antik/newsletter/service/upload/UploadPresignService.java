package cz.antik.newsletter.service.upload;

import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

import cz.antik.newsletter.configuration.S3Properties;
import cz.antik.newsletter.model.upload.PresignUploadRequest;
import cz.antik.newsletter.model.upload.PresignUploadResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;

@Service
public class UploadPresignService {

    private final S3Presigner presigner;
    private final UploadKeyService keyService;
    private final S3Properties props;

    public UploadPresignService(S3Presigner presigner, UploadKeyService keyService, S3Properties props) {
        this.presigner = presigner;
        this.keyService = keyService;
        this.props = props;
    }

    public PresignUploadResponse presign(PresignUploadRequest req) {
        UploadSpec spec = keyService.resolve(req);

        PutObjectRequest.Builder put = PutObjectRequest.builder()
                                                       .bucket(spec.bucket())
                                                       .key(spec.key())
                                                       .contentType(spec.contentType());
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", spec.contentType());
        if (spec.cacheControl() != null) {
            put.cacheControl(spec.cacheControl());
            headers.put("Cache-Control", spec.cacheControl());
        }

        PresignedPutObjectRequest presigned = presigner.presignPutObject(p -> p
            .signatureDuration(Duration.ofMinutes(props.presignMinutes()))
            .putObjectRequest(put.build()));

        return new PresignUploadResponse(presigned.url().toString(), spec.key(), spec.publicUrl(), headers);
    }
}
