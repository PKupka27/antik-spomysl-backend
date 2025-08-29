package cz.antik.newsletter.wp;
import com.amazonaws.services.s3.AmazonS3;

import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.EOFException;
import java.io.IOException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import javax.net.ssl.SSLException;
import java.time.Duration;
import java.util.Map;

public final class Http {
    private Http() {}

    private static final String UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Safari/537.36";
    private static final int TIMEOUT_MS = (int) Duration.ofSeconds(45).toMillis();

    /** Generic GET with retries (HTTP allowed, no https forcing). */
    public static Document getWithRetries(String url, Map<String,String> cookies, int maxRetries) throws IOException {
        IOException last = null;
        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            try {
                Connection conn = Jsoup.connect(url)
                    .userAgent(UA)
                    .timeout(TIMEOUT_MS)
                    .maxBodySize(0)
                    .followRedirects(true)
                    .ignoreHttpErrors(false)
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .header("Accept-Language", "cs-CZ,cs;q=0.9,en;q=0.8")
                    .header("Cache-Control", "no-cache")
                    .header("Pragma", "no-cache")
                    .header("Connection", "close"); // reduce flaky keep-alives

                if (cookies != null && !cookies.isEmpty()) conn.cookies(cookies);

                return conn.get();
            } catch (IOException ex) {
                last = ex;
                if (!isRetryable(ex) || attempt == maxRetries) break;
                try { Thread.sleep(400L * (1L << (attempt - 1))); } catch (InterruptedException ignored) {}
            }
        }
        throw last != null ? last : new IOException("Unknown GET failure: " + url);
    }

    public static Connection.Response postForm(String url, Map<String,String> data, Map<String,String> cookies) throws IOException {
        Connection conn = Jsoup.connect(url)
            .userAgent(UA)
            .timeout(TIMEOUT_MS)
            .followRedirects(true)
            .ignoreHttpErrors(false)
            .maxBodySize(0)
            .header("Content-Type", "application/x-www-form-urlencoded")
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "cs-CZ,cs;q=0.9,en;q=0.8")
            .header("Connection", "close");

        if (cookies != null && !cookies.isEmpty()) conn.cookies(cookies);
        if (data != null) conn.data(data);

        return conn.method(Connection.Method.POST).execute();
    }

    private static boolean isRetryable(IOException ex) {
        if (ex instanceof SocketTimeoutException) return true;
        if (ex instanceof SocketException) return true;
        if (ex instanceof EOFException) return true;
        if (ex instanceof SSLException) return true;
        String msg = ex.getMessage();
        return msg != null && msg.toLowerCase().contains("connection reset");
    }
}