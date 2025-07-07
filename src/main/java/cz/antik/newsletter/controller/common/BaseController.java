package cz.antik.newsletter.controller.common;

import org.springframework.web.bind.annotation.CrossOrigin;

@CrossOrigin(origins = {"http://antik-spomysl-newsletter.s3-website.eu-north-1.amazonaws.com/", "http://localhost:4200", "http://localhost:4201", "http://localhost:3000",
                        "http://antik-spomysl.cz.s3-website.eu-north-1.amazonaws.com/", "http://antik-admin.s3-website.eu-north-1.amazonaws.com/",
                        "https://www.antik-spomysl.cz", "https://antik-spomysl.cz", "https://app.antik-be.cz"}, allowCredentials = "true")
public abstract class BaseController {
}