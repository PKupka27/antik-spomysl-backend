package cz.antik.newsletter.model;

import java.io.InputStream;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CompressFileResult {

    private InputStream result;

    private int sizeOfFile;

}