package com.sobeseda.service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.sobeseda.model.InterviewItem;
import com.sobeseda.model.InterviewReport;
import com.sobeseda.model.TopicResult;
import com.sobeseda.util.Times;

import java.awt.Color;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

public final class PdfReportExporter {

    private static final Color INK = new Color(0x1F, 0x23, 0x2E);
    private static final Color MUTED = new Color(0x6B, 0x71, 0x80);
    private static final Color LINE = new Color(0xD8, 0xDD, 0xE6);
    private static final Color ACCENT = new Color(0x3F, 0x3F, 0xC8);
    private static final Color HEAD_BACKGROUND = new Color(0xEE, 0xF1, 0xF6);

    private static final String[] FONT_CANDIDATES = {
            "C:/Windows/Fonts/segoeui.ttf",
            "C:/Windows/Fonts/arial.ttf",
            "C:/Windows/Fonts/DejaVuSans.ttf"
    };

    public void export(InterviewReport report, Path target) {
        try (OutputStream out = Files.newOutputStream(target)) {
            Document document = new Document(PageSize.A4, 42, 42, 44, 42);
            PdfWriter.getInstance(document, out);
            document.open();
            try {
                write(report, document);
            } finally {
                document.close();
            }
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось записать файл " + target.getFileName(), e);
        } catch (DocumentException e) {
            throw new IllegalStateException("Не удалось сформировать PDF", e);
        }
    }

    private void write(InterviewReport report, Document document) throws DocumentException, IOException {
        BaseFont base = baseFont();
        Font title = new Font(base, 19, Font.BOLD, INK);
        Font subtitle = new Font(base, 10, Font.NORMAL, MUTED);
        Font section = new Font(base, 13, Font.BOLD, INK);
        Font body = new Font(base, 10.5f, Font.NORMAL, INK);
        Font small = new Font(base, 9, Font.NORMAL, MUTED);
        Font head = new Font(base, 9.5f, Font.BOLD, INK);
        Font percent = new Font(base, 26, Font.BOLD, ACCENT);

        document.add(new Paragraph("Отчёт о собеседовании", title));
        document.add(spaced(new Paragraph(report.interview().candidateName() + " · "
                + report.interview().type().label() + " · "
                + report.interview().mode().label() + " · "
                + Times.dateTime(report.interview().startedAt()), subtitle), 2f));
        document.add(spaced(new Paragraph(report.interview().topicsLabel(), small), 14f));

        PdfPTable summary = new PdfPTable(4);
        summary.setWidthPercentage(100);
        summary.setSpacingAfter(16f);
        summary.addCell(metric("Всего вопросов", String.valueOf(report.total()), base));
        summary.addCell(metric("Зачёт", String.valueOf(report.pass()), base));
        summary.addCell(metric("Незачёт", String.valueOf(report.fail()), base));
        summary.addCell(metric("Без оценки", String.valueOf(report.ungraded()), base));
        document.add(summary);

        document.add(spaced(new Paragraph("Успешных ответов: " + report.successPercent() + "%", percent), 6f));

        document.add(spaced(new Paragraph("Результаты по темам", section), 8f));
        PdfPTable topics = new PdfPTable(new float[]{4f, 1.2f, 1.2f, 1.2f, 1.2f});
        topics.setWidthPercentage(100);
        topics.setSpacingAfter(16f);
        for (String header : List.of("Тема", "Всего", "Зачёт", "Незачёт", "%")) {
            topics.addCell(headCell(header, head));
        }
        for (TopicResult result : report.topics()) {
            topics.addCell(bodyCell(result.topicName(), body));
            topics.addCell(numberCell(String.valueOf(result.total()), body));
            topics.addCell(numberCell(String.valueOf(result.pass()), body));
            topics.addCell(numberCell(String.valueOf(result.fail()), body));
            topics.addCell(numberCell(result.successPercent() + "%", body));
        }
        document.add(topics);

        document.add(spaced(new Paragraph("Вопросы без зачёта", section), 8f));
        List<InterviewItem> failed = report.failedItems();
        if (failed.isEmpty()) {
            document.add(spaced(new Paragraph("Все оценённые вопросы сданы.", body), 12f));
        } else {
            int number = 1;
            for (InterviewItem item : failed) {
                Paragraph question = new Paragraph(number++ + ". [" + item.topicName() + "] " + item.questionText(), body);
                question.setSpacingBefore(6f);
                document.add(question);
                if (item.comment() != null && !item.comment().isBlank()) {
                    document.add(new Paragraph("Комментарий: " + item.comment(), small));
                }
            }
        }

        document.add(spaced(new Paragraph("Общая заметка о кандидате", section), 14f));
        document.add(new Paragraph(report.note() == null || report.note().isBlank()
                ? "Заметка не заполнена."
                : report.note(), body));

        document.add(spaced(new Paragraph("Сформировано: " + Times.dateTime(Instant.now()), small), 20f));
    }

    private Paragraph spaced(Paragraph paragraph, float after) {
        paragraph.setSpacingAfter(after);
        return paragraph;
    }

    private PdfPCell metric(String caption, String value, BaseFont base) {
        PdfPCell cell = new PdfPCell();
        cell.setBorderColor(LINE);
        cell.setPadding(10f);
        cell.setBackgroundColor(HEAD_BACKGROUND);
        Paragraph valueParagraph = new Paragraph(value, new Font(base, 18, Font.BOLD, INK));
        valueParagraph.setAlignment(Element.ALIGN_LEFT);
        Paragraph captionParagraph = new Paragraph(caption, new Font(base, 9, Font.NORMAL, MUTED));
        cell.addElement(captionParagraph);
        cell.addElement(valueParagraph);
        return cell;
    }

    private PdfPCell headCell(String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(HEAD_BACKGROUND);
        cell.setBorderColor(LINE);
        cell.setPadding(6f);
        return cell;
    }

    private PdfPCell bodyCell(String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBorderColor(LINE);
        cell.setPadding(6f);
        return cell;
    }

    private PdfPCell numberCell(String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBorderColor(LINE);
        cell.setPadding(6f);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        return cell;
    }

    private BaseFont baseFont() throws DocumentException, IOException {
        for (String candidate : FONT_CANDIDATES) {
            Path path = Path.of(candidate);
            if (Files.isReadable(path)) {
                return BaseFont.createFont(candidate, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
            }
        }
        return BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, BaseFont.NOT_EMBEDDED);
    }
}
