//package cz.antik.newsletter.wp;
//
//import com.amazonaws.services.s3.AmazonS3;
//import com.amazonaws.services.s3.model.ObjectMetadata;
//
//import org.springframework.stereotype.Service;
//
//import java.io.IOException;
//import java.io.InputStream;
//import java.net.HttpURLConnection;
//import java.net.URL;
//import java.security.MessageDigest;
//import java.util.Locale;
//import java.util.Map;
//import java.util.stream.Collectors;
//
//@Service
//public class UploadController {
//
//    private static final String UA =
//        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Safari/537.36";
//
//    /**
//     * Downloads an (authenticated) WP image and uploads it to S3.
//     * @param imageUrl  the WP image URL (can require auth)
//     * @param keyName   S3 object key (pass null to auto-generate from content hash)
//     * @param bucket    S3 bucket name
//     * @param session   your logged-in WP session holding cookies
//     * @param amazonS3  your existing AmazonS3 client
//     * @return public/virtual URL to the uploaded object (adjust domain if you use a CDN)
//     */
//    public String uploadWpImageToS3(String imageUrl,
//                                     String keyName,
//                                     String bucket,
//                                     WpAuthSession session,
//                                     AmazonS3 amazonS3) {
//        try {
//            HttpURLConnection conn = openAuthed(imageUrl, session.cookies(), session.baseUrl());
//            int code = conn.getResponseCode();
//
//            // follow one redirect manually if needed (keeps headers/cookies)
//            if (code / 100 == 3) {
//                String loc = conn.getHeaderField("Location");
//                if (loc != null && !loc.isBlank()) {
//                    conn.disconnect();
//                    conn = openAuthed(resolveUrl(imageUrl, loc), session.cookies(), session.baseUrl());
//                    code = conn.getResponseCode();
//                }
//            }
//
//            if (code != HttpURLConnection.HTTP_OK) {
//                throw new IOException("Failed to download image. HTTP " + code);
//            }
//
//            String contentType = normalizeContentType(conn.getContentType(), imageUrl);
//            int contentLength = conn.getContentLength(); // -1 if unknown
//
//            // Build metadata
//            ObjectMetadata md = new ObjectMetadata();
//            md.setContentType(contentType);
//            md.setCacheControl("max-age=1864000");
//            if (contentLength > 0) md.setContentLength(contentLength);
//
//            // Decide key
//            if (keyName == null || keyName.isBlank()) {
//                // content-addressed key: sha256 + extension
//                String ext = guessExtension(imageUrl, contentType);
//                try (InputStream isForHash = conn.getInputStream()) {
//                    String sha = sha256Hex(isForHash);
//                    keyName = "uploads/wp/" + sha + ext;
//                }
//                // reopen connection for actual upload (we consumed the stream)
//                conn.disconnect();
//                conn = openAuthed(imageUrl, session.cookies(), session.baseUrl());
//                if (conn.getResponseCode() / 100 == 3) {
//                    String loc = conn.getHeaderField("Location");
//                    if (loc != null && !loc.isBlank()) {
//                        conn.disconnect();
//                        conn = openAuthed(resolveUrl(imageUrl, loc), session.cookies(), session.baseUrl());
//                    }
//                }
//            }
//
//            try (InputStream in = conn.getInputStream()) {
//                amazonS3.putObject(bucket, keyName, in, md);
//            } finally {
//                conn.disconnect();
//            }
//
//            // return your preferred URL form (adjust for region/CDN if needed)
//            return "https://" + bucket + ".s3.amazonaws.com/" + keyName;
//
//        } catch (Exception e) {
//            throw new RuntimeException("Error downloading or uploading image: " + e.getMessage(), e);
//        }
//    }
//
//    private HttpURLConnection openAuthed(String url, Map<String,String> cookies, String baseUrl) throws IOException {
//        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
//        c.setInstanceFollowRedirects(false); // we handle one manual hop to preserve headers
//        c.setRequestMethod("GET");
//        c.setConnectTimeout(20_000);
//        c.setReadTimeout(60_000);
//        c.setRequestProperty("User-Agent", UA);
//        c.setRequestProperty("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8");
//        c.setRequestProperty("Referer", baseUrl + "/");
//        c.setRequestProperty("Accept-Language", "cs-CZ,cs;q=0.9,en;q=0.8");
//        c.setRequestProperty("Connection", "close");
//        if (cookies != null && !cookies.isEmpty()) {
//            c.setRequestProperty("Cookie", cookies.entrySet().stream()
//                .map(e -> e.getKey() + "=" + e.getValue())
//                .collect(Collectors.joining("; ")));
//        }
//        c.connect();
//        return c;
//    }
//
//    private static String normalizeContentType(String ct, String imageUrl) {
//        if (ct == null || ct.isBlank()) {
//            // guess from URL if header missing
//            return switch (guessExtension(imageUrl, "")) {
//                case ".png"  -> "image/png";
//                case ".gif"  -> "image/gif";
//                case ".webp" -> "image/webp";
//                case ".avif" -> "image/avif";
//                case ".svg"  -> "image/svg+xml";
//                default      -> "image/jpeg";
//            };
//        }
//        return ct.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
//    }
//
//    private static String guessExtension(String imageUrl, String contentType) {
//        String lower = imageUrl.toLowerCase(Locale.ROOT);
//        if (lower.matches(".*\\.(jpe?g)(\\?.*)?$")) return ".jpg";
//        if (lower.matches(".*\\.(png)(\\?.*)?$"))  return ".png";
//        if (lower.matches(".*\\.(gif)(\\?.*)?$"))  return ".gif";
//        if (lower.matches(".*\\.(webp)(\\?.*)?$")) return ".webp";
//        if (lower.matches(".*\\.(avif)(\\?.*)?$")) return ".avif";
//        if (lower.matches(".*\\.(svg)(\\?.*)?$"))  return ".svg";
//        return switch (contentType == null ? "" : contentType.toLowerCase(Locale.ROOT)) {
//            case "image/png" -> ".png";
//            case "image/gif" -> ".gif";
//            case "image/webp" -> ".webp";
//            case "image/avif" -> ".avif";
//            case "image/svg+xml" -> ".svg";
//            default -> ".jpg";
//        };
//    }
//
//    private static String sha256Hex(InputStream in) throws Exception {
//        MessageDigest md = MessageDigest.getInstance("SHA-256");
//        byte[] buf = new byte[8192];
//        int r;
//        while ((r = in.read(buf)) != -1) md.update(buf, 0, r);
//        byte[] d = md.digest();
//        StringBuilder sb = new StringBuilder(d.length * 2);
//        for (byte b : d) sb.append(String.format("%02x", b));
//        return sb.toString();
//    }
//
//    private static String resolveUrl(String base, String location) {
//        try {
//            return new URL(new URL(base), location).toString();
//        } catch (Exception e) {
//            return location;
//        }
//    }
//
//
//}