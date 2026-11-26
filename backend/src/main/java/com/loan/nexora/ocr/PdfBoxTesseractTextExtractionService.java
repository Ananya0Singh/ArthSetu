package com.loan.nexora.ocr;

import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Default extractor: PDFBox for text-based PDFs; Tesseract (Tess4J) as an OPTIONAL OCR engine for
 * images and scanned PDFs. No paid/external service is required. If Tesseract or its language data
 * is not installed, image/scanned documents simply yield a failure result and the document goes to
 * manual officer review — the application never crashes.
 */
@Slf4j
@Service
public class PdfBoxTesseractTextExtractionService implements DocumentTextExtractionService {

    private static final int MIN_USEFUL_TEXT = 20;
    private static final int MAX_OCR_PDF_PAGES = 3;
    private static final int MAX_TEXT_CHARS = 30_000;

    @Value("${app.ocr.enabled:true}")
    private boolean ocrEnabled;

    @Value("${app.ocr.tessdata-path:}")
    private String tessdataPath;

    @Value("${app.ocr.language:eng}")
    private String ocrLanguage;

    @Override
    public ExtractionResult extract(Path file, String contentType) {
        try {
            String type = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
            boolean pdf = type.contains("pdf") || file.toString().toLowerCase(Locale.ROOT).endsWith(".pdf");
            return pdf ? extractPdf(file) : extractImage(file);
        } catch (Throwable t) { // includes LinkageError from missing native libs
            log.warn("Text extraction failed: {}", t.getClass().getSimpleName());
            return ExtractionResult.failure("The document could not be read automatically.");
        }
    }

    private ExtractionResult extractPdf(Path file) {
        try (PDDocument doc = Loader.loadPDF(file.toFile())) {
            String text = new PDFTextStripper().getText(doc);
            if (text != null && text.strip().length() >= MIN_USEFUL_TEXT) {
                return new ExtractionResult(true, cap(text), "PDF_TEXT", null);
            }
            // Scanned PDF: no text layer -> OCR the first pages if available.
            if (!ocrEnabled) return ExtractionResult.failure("Scanned PDF and OCR is not enabled.");
            PDFRenderer renderer = new PDFRenderer(doc);
            StringBuilder sb = new StringBuilder();
            int pages = Math.min(doc.getNumberOfPages(), MAX_OCR_PDF_PAGES);
            for (int i = 0; i < pages; i++) {
                sb.append(ocr(renderer.renderImageWithDPI(i, 200))).append('\n');
            }
            return result(sb.toString());
        } catch (Throwable t) {
            log.warn("PDF extraction failed: {}", t.getClass().getSimpleName());
            return ExtractionResult.failure("The PDF could not be read automatically.");
        }
    }

    private ExtractionResult extractImage(Path file) {
        if (!ocrEnabled) return ExtractionResult.failure("OCR is not enabled.");
        try {
            BufferedImage image = ImageIO.read(file.toFile());
            if (image == null) return ExtractionResult.failure("The image could not be decoded.");
            return result(ocr(image));
        } catch (Throwable t) {
            log.warn("Image OCR failed: {}", t.getClass().getSimpleName());
            return ExtractionResult.failure("OCR is unavailable or failed for this image.");
        }
    }

    private String ocr(BufferedImage image) throws Exception {
        net.sourceforge.tess4j.Tesseract tesseract = new net.sourceforge.tess4j.Tesseract();
        if (tessdataPath != null && !tessdataPath.isBlank()) tesseract.setDatapath(tessdataPath);
        tesseract.setLanguage(ocrLanguage);
        return tesseract.doOCR(image);
    }

    private ExtractionResult result(String text) {
        if (text == null || text.strip().length() < MIN_USEFUL_TEXT) {
            return ExtractionResult.failure("No readable text was found in the document.");
        }
        return new ExtractionResult(true, cap(text), "OCR", null);
    }

    private String cap(String text) {
        String t = text.strip();
        return t.length() > MAX_TEXT_CHARS ? t.substring(0, MAX_TEXT_CHARS) : t;
    }
}
