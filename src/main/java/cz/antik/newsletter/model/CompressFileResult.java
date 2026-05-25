package cz.antik.newsletter.model;

import java.io.InputStream;

public record CompressFileResult(InputStream result, int sizeOfFile) {}
