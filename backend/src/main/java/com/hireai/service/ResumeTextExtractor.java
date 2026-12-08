package com.hireai.service;

import org.apache.tika.Tika;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.nio.file.Path;

/** Extracts plain text from PDF / DOCX / DOC / TXT / RTF / ODT using Apache Tika. */
@Component
public class ResumeTextExtractor {

    private final Tika tika = new Tika();

    public String extract(Path file) {
        try {
            return clean(tika.parseToString(file));
        } catch (Exception e) {
            throw new IllegalStateException("Could not read resume: " + e.getMessage(), e);
        }
    }

    public String extract(InputStream in) {
        try (in) {
            return clean(tika.parseToString(in));
        } catch (Exception e) {
            throw new IllegalStateException("Could not read resume: " + e.getMessage(), e);
        }
    }

    private static String clean(String text) {
        return text == null ? "" : text.replaceAll("[ \\t]+", " ").trim();
    }
}
