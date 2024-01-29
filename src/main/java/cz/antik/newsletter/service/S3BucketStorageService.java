package cz.antik.newsletter.service;

import com.amazonaws.AmazonClientException;
import com.amazonaws.AmazonServiceException;
import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.model.*;
import org.imgscalr.Scalr;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLConnection;
import java.util.Iterator;

import cz.antik.newsletter.model.FileUploadResponse;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;

@Service
public class S3BucketStorageService {

    private Logger logger = LoggerFactory.getLogger(S3BucketStorageService.class);

    @Autowired
    private AmazonS3 amazonS3Client;

    @Value("${application.bucket.name}")
    private String bucketName;

    private int size = 0;

    /**
     * Upload file into AWS S3
     *
     * @param keyName
     * @param file
     * @return String
     */
    public FileUploadResponse uploadFile(String keyName, MultipartFile file) {
        try {
            ObjectMetadata metadata = new ObjectMetadata();
//            InputStream img = resize(file);
            InputStream img = compressImage(file);
            metadata.setContentLength(size);

            PutObjectResult putObjectResult = amazonS3Client.putObject(bucketName, keyName, img, metadata);
            return new FileUploadResponse(keyName);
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

    private InputStream resize(MultipartFile multipartFile) throws IOException {
        BufferedImage image = ImageIO.read(multipartFile.getInputStream());
        BufferedImage scaledImg = Scalr.resize(image, 1280, 960);
        ByteArrayOutputStream os = new ByteArrayOutputStream();
        ImageIO.write(scaledImg, "jpeg", os);
        InputStream is = new ByteArrayInputStream(os.toByteArray());
        size = os.size();
        return is;
    }

    public InputStream compressImage(MultipartFile image) throws IOException {

        InputStream inputStream = image.getInputStream();
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        float imageQuality = 0.3f;

        // Create the buffered image
        BufferedImage bufferedImage = ImageIO.read(inputStream);

        // Get image writers
        Iterator<ImageWriter> imageWriters = ImageIO.getImageWritersByFormatName("jpg"); // Input your Format Name here

        if (!imageWriters.hasNext())
            throw new IllegalStateException("Writers Not Found!!");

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
        size = outputStream.size();

        // close all streams
        inputStream.close();
        outputStream.close();
        imageOutputStream.close();
        imageWriter.dispose();

        return is;
    }

    public String getmainImageOnS3(String urlString) {
        String imageName = urlString.replace("https://www.antik-spomysl.cz/wp-content/uploads/2023/12/", "");
        return "https://antik-pictures.s3.eu-north-1.amazonaws.com/" + imageName;
    }

    public String downloadImage(String urlString) {
        URL url;
//        String urlString="https://www.antik-spomysl.cz/wp-content/uploads/2023/12/IMG_9509-470x353.jpg";
        try {
            url = new URL(urlString);
        } catch (MalformedURLException e) {
            logger.info("Error: " + e.getMessage());
            return urlString;
        }
        URLConnection uc = null;
        try {
            uc = url.openConnection();
        } catch (IOException e) {
            logger.info("Error: " + e.getMessage());
            return urlString;
        }
        uc.addRequestProperty("User-Agent",
                              "Mozilla/4.0 (compatible; MSIE 6.0; Windows NT 5.0)");
        try {
            uc.connect();
        } catch (IOException e) {
            logger.info("Error: " + e.getMessage());
            return urlString;
        }
        try {
            uc.getInputStream();
        } catch (IOException e) {
            logger.info("Error: " + e.getMessage());
            return urlString;
        }
        BufferedInputStream in = null;
        try {
            in = new BufferedInputStream(uc.getInputStream());
        } catch (IOException e) {
            logger.info("Error: " + e.getMessage());
            return urlString;
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[1024];
            int n = 0;
            while (true)
            {
                try {
                    if (!(-1 != (n=in.read(buf))))
                        break;
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
                out.write(buf, 0, n);
            }
            String imageName = urlString.replace("https://www.antik-spomysl.cz/wp-content/uploads/2023/12/", "");

            ObjectMetadata metadata = new ObjectMetadata();

            ByteArrayInputStream in2 = new ByteArrayInputStream(out.toByteArray());

            PutObjectResult putObjectResult = amazonS3Client.putObject(bucketName, imageName, in2, metadata);

        try {
            out.close();
            in.close();
            in2.close();
        } catch (IOException e) {
            logger.info("Error: " + e.getMessage());
            return urlString;
        }

        return "https://antik-pictures.s3.eu-north-1.amazonaws.com/" + imageName;
    }

}
