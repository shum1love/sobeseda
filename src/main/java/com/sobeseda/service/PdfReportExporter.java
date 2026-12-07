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
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfContentByte;
import com.sobeseda.model.InterviewItem;
import com.sobeseda.model.InterviewReport;
import com.sobeseda.model.Difficulty;
import com.sobeseda.model.TopicResult;
import com.sobeseda.model.Verdict;
import com.sobeseda.model.InterviewStatus;
import com.sobeseda.util.Times;

import java.awt.Color;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.Duration;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class PdfReportExporter {

    private static final Color INK = new Color(0x1F, 0x23, 0x2E);
    private static final Color MUTED = new Color(0x6B, 0x71, 0x80);
    private static final Color LINE = new Color(0xD8, 0xDD, 0xE6);
    private static final Color ACCENT = new Color(0x3F, 0x3F, 0xC8);
    private static final Color HEAD_BACKGROUND = new Color(0xEE, 0xF1, 0xF6);
    private static final Color PASS_BACKGROUND = new Color(0xEC, 0xF8, 0xF0);
    private static final Color FAIL_BACKGROUND = new Color(0xF9, 0xEC, 0xEC);
    private static final Color SKIP_BACKGROUND = new Color(0xFB, 0xF5, 0xE8);
    private static final Color UNGRADED_BACKGROUND = new Color(0xF4, 0xF2, 0xE8);
    private static final Color PASS_TEXT = new Color(0x1E, 0x68, 0x3B);
    private static final Color FAIL_TEXT = new Color(0xA5, 0x29, 0x29);
    private static final Color SKIP_TEXT = new Color(0x8A, 0x62, 0x12);

    private static final String[] FONT_CANDIDATES = {
            "C:/Windows/Fonts/segoeui.ttf",
            "C:/Windows/Fonts/arial.ttf",
            "C:/Windows/Fonts/DejaVuSans.ttf",
            "/Library/Fonts/Arial Unicode.ttf",
            "/System/Library/Fonts/Supplemental/Arial Unicode.ttf",
            "/System/Library/Fonts/Supplemental/DejaVu Sans.ttf",
            "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
            "/usr/share/fonts/dejavu/DejaVuSans.ttf"
    };

    public void export(InterviewReport report, Path target) {
        try (OutputStream out = Files.newOutputStream(target)) {
            Document document = new Document(PageSize.A4, 42, 42, 44, 42);
            PdfWriter writer = PdfWriter.getInstance(document, out);
            writer.setPageEvent(new FooterEvent());
            document.open();
            document.addTitle("Отчёт о собеседовании — " + report.interview().candidateName());
            document.addAuthor("Sobeseda");
            document.addSubject("Итоги собеседования кандидата " + report.interview().candidateName());
            document.addKeywords("собеседование, интервью, отчёт, кандидат");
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
        document.add(spaced(new Paragraph(report.interview().candidateName(), subtitle), 2f));
        document.add(spaced(new Paragraph(report.interview().type().label() + " · "
                + report.interview().mode().label() + " · "
                + report.interview().status().label(), subtitle), 12f));

        PdfPTable details = new PdfPTable(new float[]{1f, 1f});
        details.setWidthPercentage(100);
        details.setSpacingAfter(12f);
        details.addCell(infoCell("Начало", Times.dateTime(report.interview().startedAt()), base));
        details.addCell(infoCell("Завершение", Times.dateTime(report.interview().finishedAt()), base));
        details.addCell(infoCell("Темы", valueOrDash(report.interview().topicsLabel()), base));
        details.addCell(infoCell("Длительность", duration(report), base));
        document.add(details);

        if (report.interview().status() == InterviewStatus.IN_PROGRESS) {
            PdfPCell warning = new PdfPCell(new Phrase(
                    "Собеседование ещё не завершено. Итоги ниже отражают только текущие оценки.",
                    new Font(base, 9.5f, Font.BOLD, FAIL_TEXT)));
            warning.setBorderColor(new Color(0xD8, 0xA0, 0xA0));
            warning.setBackgroundColor(UNGRADED_BACKGROUND);
            warning.setPadding(9f);
            PdfPTable warningTable = new PdfPTable(1);
            warningTable.setWidthPercentage(100);
            warningTable.setSpacingAfter(12f);
            warningTable.addCell(warning);
            document.add(warningTable);
        }

        PdfPTable summary = new PdfPTable(5);
        summary.setWidthPercentage(100);
        summary.setSpacingAfter(12f);
        summary.addCell(metric("Всего вопросов", String.valueOf(report.total()), base));
        summary.addCell(metric("Зачёт", String.valueOf(report.pass()), base));
        summary.addCell(metric("Незачёт", String.valueOf(report.fail()), base));
        summary.addCell(metric("Пропущено", String.valueOf(report.skipped()), base));
        summary.addCell(metric("Без оценки", String.valueOf(report.ungraded()), base));
        document.add(summary);

        document.add(spaced(new Paragraph("Успешных ответов: " + report.successPercent() + "%", percent), 4f));
        document.add(spaced(new Paragraph(conclusion(report), body), 14f));

        document.add(spaced(new Paragraph("Результаты по темам", section), 8f));
        PdfPTable topics = new PdfPTable(new float[]{4f, 1.1f, 1.1f, 1.1f, 1.1f, 1.1f});
        topics.setWidthPercentage(100);
        topics.setSpacingAfter(16f);
        topics.setHeaderRows(1);
        for (String header : List.of("Тема", "Всего", "Зачёт", "Незачёт", "Пропущено", "%")) {
            topics.addCell(headCell(header, head));
        }
        if (report.topics().isEmpty()) {
            PdfPCell empty = new PdfPCell(new Phrase("В собеседовании нет вопросов.", body));
            empty.setColspan(6);
            empty.setBorderColor(LINE);
            empty.setPadding(7f);
            topics.addCell(empty);
        }
        for (TopicResult result : report.topics()) {
            topics.addCell(bodyCell(result.topicName(), body));
            topics.addCell(numberCell(String.valueOf(result.total()), body));
            topics.addCell(numberCell(String.valueOf(result.pass()), body));
            topics.addCell(numberCell(String.valueOf(result.fail()), body));
            topics.addCell(numberCell(String.valueOf(result.skipped()), body));
            topics.addCell(numberCell(result.successPercent() + "%", body));
        }
        document.add(topics);

        document.add(spaced(new Paragraph("Результаты по сложности", section), 8f));
        PdfPTable difficultyTable = difficultyTable(report.items(), base, head, body);
        difficultyTable.setWidthPercentage(100);
        difficultyTable.setSpacingAfter(16f);
        document.add(difficultyTable);

        document.add(spaced(new Paragraph("Разбор вопросов", section), 8f));
        if (report.items().isEmpty()) {
            document.add(spaced(new Paragraph("Вопросы не найдены.", body), 12f));
        } else {
            int number = 1;
            for (InterviewItem item : report.items()) {
                PdfPTable card = questionCard(number++, item, base, head, body, small);
                card.setWidthPercentage(100);
                card.setSpacingAfter(8f);
                document.add(card);
            }
        }

        document.add(spaced(new Paragraph("Общая заметка о кандидате", section), 14f));
        document.add(new Paragraph(report.note() == null || report.note().isBlank()
                ? "Заметка не заполнена."
                : report.note(), body));

        document.add(spaced(new Paragraph("Сформировано: " + Times.dateTime(Instant.now()), small), 20f));
    }

    private PdfPTable difficultyTable(List<InterviewItem> items, BaseFont base, Font head, Font body) {
        Map<Difficulty, DifficultyCounters> counters = new EnumMap<>(Difficulty.class);
        for (Difficulty difficulty : Difficulty.values()) {
            counters.put(difficulty, new DifficultyCounters());
        }
        for (InterviewItem item : items) {
            Difficulty difficulty = item.difficulty() == null ? Difficulty.MIDDLE : item.difficulty();
            counters.get(difficulty).add(item.verdict());
        }

        PdfPTable table = new PdfPTable(new float[]{3f, 1.1f, 1.1f, 1.1f, 1.1f, 1.1f});
        for (String header : List.of("Сложность", "Всего", "Зачёт", "Незачёт", "Пропущено", "Без оценки")) {
            table.addCell(headCell(header, head));
        }
        table.setHeaderRows(1);
        for (Difficulty difficulty : Difficulty.values()) {
            DifficultyCounters result = counters.get(difficulty);
            table.addCell(bodyCell(difficulty.label(), body));
            table.addCell(numberCell(String.valueOf(result.total), body));
            table.addCell(numberCell(String.valueOf(result.pass), body));
            table.addCell(numberCell(String.valueOf(result.fail), body));
            table.addCell(numberCell(String.valueOf(result.skipped), body));
            table.addCell(numberCell(String.valueOf(result.ungraded()), body));
        }
        return table;
    }

    private PdfPTable questionCard(int number, InterviewItem item, BaseFont base, Font head,
                                   Font body, Font small) {
        PdfPTable card = new PdfPTable(1);
        PdfPCell cell = new PdfPCell();
        cell.setBorderColor(LINE);
        cell.setPadding(9f);

        Verdict verdict = item.verdict();
        if (verdict == Verdict.PASS) {
            cell.setBackgroundColor(PASS_BACKGROUND);
        } else if (verdict == Verdict.FAIL) {
            cell.setBackgroundColor(FAIL_BACKGROUND);
        } else if (verdict == Verdict.SKIP) {
            cell.setBackgroundColor(SKIP_BACKGROUND);
        } else {
            cell.setBackgroundColor(UNGRADED_BACKGROUND);
        }

        String verdictLabel = verdict == null ? "Без оценки" : verdict.label();
        Color verdictColor = verdict == Verdict.SKIP ? SKIP_TEXT : INK;
        Paragraph header = new Paragraph(
                "Вопрос " + number + " · " + valueOrDash(item.topicName())
                        + " · " + (item.difficulty() == null ? "Средняя" : item.difficulty().label())
                        + " · " + verdictLabel,
                new Font(base, 9.5f, Font.BOLD, verdictColor));
        header.setSpacingAfter(5f);
        cell.addElement(header);

        Paragraph question = new Paragraph(valueOrDash(item.questionText()),
                new Font(base, 11f, Font.BOLD, INK));
        question.setSpacingAfter(7f);
        cell.addElement(question);

        Paragraph answer = new Paragraph("Эталонный ответ",
                new Font(base, 9f, Font.BOLD, MUTED));
        answer.setSpacingAfter(2f);
        cell.addElement(answer);
        Paragraph answerText = new Paragraph(valueOrDash(item.questionAnswer()), body);
        answerText.setSpacingAfter(6f);
        cell.addElement(answerText);

        Paragraph comment = new Paragraph("Комментарий интервьюера",
                new Font(base, 9f, Font.BOLD, MUTED));
        comment.setSpacingAfter(2f);
        cell.addElement(comment);
        cell.addElement(new Paragraph(valueOrDash(item.comment()), small));

        card.addCell(cell);
        return card;
    }

    private PdfPCell infoCell(String label, String value, BaseFont base) {
        PdfPCell cell = new PdfPCell();
        cell.setBorderColor(LINE);
        cell.setPadding(7f);
        Paragraph labelParagraph = new Paragraph(label, new Font(base, 8.5f, Font.NORMAL, MUTED));
        labelParagraph.setSpacingAfter(2f);
        Paragraph valueParagraph = new Paragraph(value, new Font(base, 10f, Font.BOLD, INK));
        cell.addElement(labelParagraph);
        cell.addElement(valueParagraph);
        return cell;
    }

    private String conclusion(InterviewReport report) {
        int percent = report.successPercent();
        if (report.interview().status() == InterviewStatus.IN_PROGRESS) {
            return "Итоговый вывод пока преждевременен: собеседование не завершено.";
        }
        if (report.pass() + report.fail() == 0) {
            return "В собеседовании нет оценённых ответов, поэтому итоговую оценку дать нельзя.";
        }
        if (percent >= 80) {
            return "Сильный результат: большинство проверенных тем показано уверенно.";
        }
        if (percent >= 60) {
            return "Устойчивый базовый результат с заметными зонами для дополнительной проверки.";
        }
        return "Результат требует дополнительной подготовки и повторной проверки по слабым темам.";
    }

    private String duration(InterviewReport report) {
        var started = report.interview().startedAt();
        var finished = report.interview().finishedAt();
        if (started == null || finished == null) {
            return "Не завершено";
        }
        long minutes = Math.max(0, Duration.between(started, finished).toMinutes());
        if (minutes < 60) {
            return minutes + " мин";
        }
        long hours = minutes / 60;
        long remainder = minutes % 60;
        return remainder == 0 ? hours + " ч" : hours + " ч " + remainder + " мин";
    }

    private String valueOrDash(String value) {
        return value == null || value.isBlank() ? "—" : value.trim();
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

    private static final class DifficultyCounters {
        private int total;
        private int pass;
        private int fail;
        private int skipped;

        private void add(Verdict verdict) {
            total++;
            if (verdict == Verdict.PASS) {
                pass++;
            } else if (verdict == Verdict.FAIL) {
                fail++;
            } else if (verdict == Verdict.SKIP) {
                skipped++;
            }
        }

        private int ungraded() {
            return total - pass - fail - skipped;
        }
    }

    private static final class FooterEvent extends PdfPageEventHelper {
        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            PdfContentByte canvas = writer.getDirectContent();
            canvas.saveState();
            canvas.setColorFill(new java.awt.Color(0x6B, 0x71, 0x80));
            canvas.beginText();
            try {
                BaseFont font = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, BaseFont.NOT_EMBEDDED);
                canvas.setFontAndSize(font, 8);
            } catch (DocumentException | IOException e) {
                canvas.restoreState();
                return;
            }
            canvas.setTextMatrix(document.left(), 22);
            canvas.showText("Sobeseda");
            String page = "Страница " + writer.getPageNumber();
            canvas.setTextMatrix(document.right() - 52, 22);
            canvas.showText(page);
            canvas.endText();
            canvas.restoreState();
        }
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
