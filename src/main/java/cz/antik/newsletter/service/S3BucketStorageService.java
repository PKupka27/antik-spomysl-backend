package cz.antik.newsletter.service;

import com.amazonaws.AmazonClientException;
import com.amazonaws.AmazonServiceException;
import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.model.ObjectMetadata;
import com.amazonaws.services.s3.model.PutObjectResult;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;

import cz.antik.newsletter.model.CompressFileResult;
import cz.antik.newsletter.model.FileUploadResponse;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class S3BucketStorageService {

    private Logger logger = LoggerFactory.getLogger(S3BucketStorageService.class);

    private final AmazonS3 amazonS3Client;

    @Value("${application.bucket.name}")
    private String bucketName;

    @Value("${application.bucket.artregional}")
    private String artregionalBucketName;

    /**
     * Upload file into AWS S3
     *
     * @return String
     */
    public FileUploadResponse uploadFile(String keyName, MultipartFile file, String customId) {
        System.gc();
        logger.info("Total:" + Runtime.getRuntime().totalMemory());
        logger.info("Max mmemory" + Runtime.getRuntime().maxMemory());
        logger.info("Free memory" + Runtime.getRuntime().freeMemory());
        try {
            // Rotate image based on EXIF orientation

            // trying to skip compressing
            InputStream rotatedImage = ImageUtil.rotateImage(file);

            CompressFileResult compressFileResult = compressImage(rotatedImage);
            InputStream img = compressFileResult.getResult();

            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentLength(compressFileResult.getSizeOfFile());
            metadata.setCacheControl("max-age=1864000");
            metadata.setContentType("image/jpeg");

            logger.info("Size of picture: " + metadata.getContentLength());

            String fileName = customId + keyName;
//            PutObjectResult putObjectResult =
                amazonS3Client.putObject(bucketName, fileName, img, metadata);
            return new FileUploadResponse(fileName);
        } catch (OutOfMemoryError ioe) {
            logger.error("OutOfMemoryError: " + ioe.getMessage());
            Runtime.getRuntime().gc();
            this.uploadFile(keyName, file, customId);
        } catch (IOException ioe) {
            logger.error("IOException: " + ioe.getMessage());
        } catch (AmazonServiceException serviceException) {
            logger.info("AmazonServiceException: " + serviceException.getMessage());
            throw serviceException;
        } catch (AmazonClientException clientException) {
            logger.info("AmazonClientException Message: " + clientException.getMessage());
            throw clientException;
        }
        return new FileUploadResponse(keyName);
    }

    private CompressFileResult compressImage(InputStream inputStream) throws IOException {

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        float imageQuality = 0.3f;

        // Create the buffered image
        BufferedImage bufferedImage = ImageIO.read(inputStream);

        // Get image writers
        Iterator<ImageWriter> imageWriters = ImageIO.getImageWritersByFormatName("jpg"); // Input your Format Name here

        if (!imageWriters.hasNext()) {
            throw new IllegalStateException("Writers Not Found!!");
        }

        ImageWriter imageWriter = imageWriters.next();
        ImageOutputStream imageOutputStream = ImageIO.createImageOutputStream(outputStream);
        imageWriter.setOutput(imageOutputStream);

        ImageWriteParam imageWriteParam = imageWriter.getDefaultWriteParam();

        // Set the compress quality metrics
        imageWriteParam.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        imageWriteParam.setCompressionQuality(imageQuality);

        // Compress and insert the image into the byte array.
        imageWriter.write(null, new IIOImage(bufferedImage, null, null), imageWriteParam);

        InputStream is = new ByteArrayInputStream(outputStream.toByteArray());

        // close all streams
        inputStream.close();
        outputStream.close();
        imageOutputStream.close();
        imageWriter.dispose();

        return new CompressFileResult(is, outputStream.size());
    }

}