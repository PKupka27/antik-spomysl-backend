package cz.antik.newsletter.model;

import java.io.InputStream;

public class CompressFileResult {

    private InputStream result;

    private int sizeOfFile;

    public CompressFileResult(InputStream result, int sizeOfFile) {
        this.result = result;
        this.sizeOfFile = sizeOfFile;
    }

    public InputStream getResult() {
        return result;
    }

    public void setResult(InputStream result) {
        this.result = result;
    }

    public int getSizeOfFile() {
        return sizeOfFile;
    }

    public void setSizeOfFile(int sizeOfFile) {
        this.sizeOfFile = sizeOfFile;
    }
}
