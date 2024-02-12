package cz.antik.newsletter.service;

import com.drew.imaging.ImageMetadataReader;
import com.drew.imaging.ImageProcessingException;
import com.drew.metadata.Metadata;
import com.drew.metadata.MetadataException;
import com.drew.metadata.exif.ExifIFD0Directory;

import org.springframework.web.multipart.MultipartFile;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.AffineTransformOp;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

import javax.imageio.ImageIO;

public class ImageUtil {

    public static InputStream rotateImage(MultipartFile file) throws IOException {
        try (InputStream inputStream = file.getInputStream()) {
            BufferedImage image = ImageIO.read(inputStream);

            // Extract EXIF metadata
            Metadata metadata = ImageMetadataReader.readMetadata(new ByteArrayInputStream(file.getBytes()));
            ExifIFD0Directory exifIFD0Directory = metadata.getFirstDirectoryOfType(ExifIFD0Directory.class);

            // Check if the image has EXIF metadata
            if (exifIFD0Directory != null && exifIFD0Directory.containsTag(ExifIFD0Directory.TAG_ORIENTATION)) {
                int orientation = exifIFD0Directory.getInt(ExifIFD0Directory.TAG_ORIENTATION);
                // Rotate the image based on the orientation information
                image = rotateImageByExifOrientation(image, orientation);
            }

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            ImageIO.write(image, "jpg", outputStream);

            return new ByteArrayInputStream(outputStream.toByteArray());
        } catch (ImageProcessingException e) {
            throw new RuntimeException(e);
        } catch (MetadataException e) {
            throw new RuntimeException(e);
        }
    }

    private static BufferedImage rotateImageByExifOrientation(BufferedImage image, int orientation) {
        switch (orientation) {
            case 1:
                return image;
            case 2:
                return flipImageHorizontal(image);
            case 3:
                return rotateImageByDegrees(image, 180);
            case 4:
                return flipImageVertical(image);
            case 5:
                return rotateImageByDegrees(flipImageHorizontal(image), 90);
            case 6:
                return rotateImageByDegrees(image, 90);
            case 7:
                return rotateImageByDegrees(flipImageHorizontal(image), -90);
            case 8:
                return rotateImageByDegrees(image, -90);
            default:
                return image;
        }
    }

    private static BufferedImage flipImageHorizontal(BufferedImage image) {
        AffineTransform tx = AffineTransform.getScaleInstance(-1, 1);
        tx.translate(-image.getWidth(null), 0);
        AffineTransformOp op = new AffineTransformOp(tx, AffineTransformOp.TYPE_NEAREST_NEIGHBOR);
        return op.filter(image, null);
    }

    private static BufferedImage flipImageVertical(BufferedImage image) {
        AffineTransform tx = AffineTransform.getScaleInstance(1, -1);
        tx.translate(0, -image.getHeight(null));
        AffineTransformOp op = new AffineTransformOp(tx, AffineTransformOp.TYPE_NEAREST_NEIGHBOR);
        return op.filter(image, null);
    }

    private static BufferedImage rotateImageByDegrees(BufferedImage image, double angle) {
        double radians = Math.toRadians(angle);
        double sin = Math.abs(Math.sin(radians));
        double cos = Math.abs(Math.cos(radians));
        int width = image.getWidth();
        int height = image.getHeight();
        int newWidth = (int) Math.floor(width * cos + height * sin);
        int newHeight = (int) Math.floor(height * cos + width * sin);
        BufferedImage rotated = new BufferedImage(newWidth, newHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = rotated.createGraphics();
        g2d.translate((newWidth - width) / 2, (newHeight - height) / 2);
        g2d.rotate(radians, width / 2, height / 2);
        g2d.drawRenderedImage(image, null);
        g2d.dispose();
        return rotated;
    }
}
