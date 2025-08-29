package cz.antik.newsletter.wp;
import org.jsoup.Connection;
import org.jsoup.nodes.Document;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class WpAuthSession {

    private final String baseUrl; // e.g. "http://pujcovna-spomysl.cz"
    private final Map<String,String> cookies = new HashMap<>();
    private String lastUser;
    private String lastPass;

    public WpAuthSession(String baseUrl) {
        // keep http if you pass http; do not force https
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    public void login(String username, String password) throws IOException {
        this.lastUser = username;
        this.lastPass = password;

        // Prime login page (optional)
        Http.getWithRetries(baseUrl + "/wp-login.php", cookies, 1);

        Map<String,String> form = new HashMap<>();
        form.put("log", username);
        form.put("pwd", password);
        form.put("rememberme", "forever");
        form.put("redirect_to", baseUrl + "/wp-admin/");
        form.put("testcookie", "1");

        Connection.Response res = Http.postForm(baseUrl + "/wp-login.php", form, cookies);
        cookies.putAll(res.cookies());

        boolean ok = cookies.keySet().stream().anyMatch(k -> k.startsWith("wordpress_logged_in"));
        if (!ok) throw new IOException("Login failed: wordpress_logged_in cookie not present.");
    }

    public Document get(String url) throws IOException {
        Document doc = Http.getWithRetries(url, cookies, 3);
        // If bounced to login (rare on HTTP), re-login once
        if (doc.location().contains("/wp-login.php") && lastUser != null) {
            login(lastUser, lastPass);
            doc = Http.getWithRetries(url, cookies, 2);
        }
        return doc;
    }

    public Map<String,String> cookies() { return Collections.unmodifiableMap(cookies); }
    public String baseUrl() { return baseUrl; }
}