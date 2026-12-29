package com.applyguard.ai.document;

import net.sourceforge.tess4j.Tesseract;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

@Service
public class DocumentExtractionService {

    private static final Logger log = LoggerFactory.getLogger(DocumentExtractionService.class);

    @Value("${applyguard.ocr.enabled:true}")
    private boolean ocrEnabled;

    @Value("${applyguard.ocr.tessdata-path:}")
    private String tessdataPath;

    public String extractText(Path filePath, String contentType) {
        File file = filePath.toFile();
        if (!file.exists()) {
            return "";
        }

        try {
            if ("application/pdf".equalsIgnoreCase(contentType) || file.getName().toLowerCase().endsWith(".pdf")) {
                return extractFromPdf(file);
            } else if (isImage(contentType, file.getName())) {
                return extractFromImage(file);
            }
        } catch (Exception ex) {
            log.warn("Document text extraction encountered an issue for {}: {}", file.getName(), ex.getMessage());
        }
        return "";
    }

    private String extractFromPdf(File pdfFile) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdfFile)) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(document);

            if (text != null && text.trim().length() >= 30) {
                return text.trim();
            }

            if (ocrEnabled) {
                PDFRenderer renderer = new PDFRenderer(document);
                StringBuilder ocrText = new StringBuilder();
                int pagesToScan = Math.min(document.getNumberOfPages(), 3);
                for (int page = 0; page < pagesToScan; page++) {
                    BufferedImage image = renderer.renderImageWithDPI(page, 200, ImageType.RGB);
                    String pageText = runOcr(image);
                    if (!pageText.isBlank()) {
                        ocrText.append(pageText).append("\n");
                    }
                }
                return ocrText.toString().trim();
            }
            return text != null ? text.trim() : "";
        }
    }

    private String extractFromImage(File imageFile) throws IOException {
        if (!ocrEnabled) {
            return "";
        }
        BufferedImage image = ImageIO.read(imageFile);
        if (image == null) {
            return "";
        }
        return runOcr(image).trim();
    }

    private String runOcr(BufferedImage image) {
        try {
            Tesseract tesseract = new Tesseract();
            if (tessdataPath != null && !tessdataPath.isBlank()) {
                tesseract.setDatapath(tessdataPath);
            }
            tesseract.setLanguage("eng");
            return tesseract.doOCR(image);
        } catch (Throwable t) {
            log.info("OCR skipped (Tesseract native engine unavailable): {}", t.getMessage());
            return "";
        }
    }

    private boolean isImage(String contentType, String fileName) {
        if (contentType != null && (contentType.equalsIgnoreCase("image/jpeg") || contentType.equalsIgnoreCase("image/png"))) {
            return true;
        }
        String lower = fileName.toLowerCase();
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png");
    }
}
