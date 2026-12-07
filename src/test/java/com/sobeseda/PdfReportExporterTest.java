package com.sobeseda;

import com.sobeseda.model.InterviewMode;
import com.sobeseda.model.InterviewReport;
import com.sobeseda.model.InterviewSession;
import com.sobeseda.model.Topic;
import com.sobeseda.model.Verdict;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.sobeseda.service.PdfReportExporter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfReportExporterTest {

    @TempDir
    Path directory;

    @Test
    void exportsReadablePdfWithCyrillicReport() throws IOException {
        try (Fixtures fixtures = new Fixtures()) {
            Topic topic = fixtures.topicWithQuestions("Java Core", 3);
            InterviewSession session = fixtures.interviews.startTopicInterview("Иван Петров", topic.id(),
                    InterviewMode.SELF);
            fixtures.interviews.setVerdict(session.items().get(0), Verdict.PASS);
            fixtures.interviews.setVerdict(session.items().get(1), Verdict.FAIL);
            fixtures.interviews.setVerdict(session.items().get(2), Verdict.SKIP);
            fixtures.interviews.setComment(session.items().get(1), "Не объяснил устройство кучи");
            InterviewReport report = fixtures.interviews.complete(session.interview().id(),
                    "Рекомендую на Middle");

            Path target = directory.resolve("report.pdf");
            new PdfReportExporter().export(report, target);

            assertTrue(Files.exists(target));
            byte[] bytes = Files.readAllBytes(target);
            assertTrue(bytes.length > 1000, "PDF подозрительно маленький");
            assertEquals("%PDF", new String(bytes, 0, 4, StandardCharsets.US_ASCII));

            String text = extractText(target);
            assertTrue(text.contains("Иван Петров"));
            assertTrue(text.contains("Результаты по темам"));
            assertTrue(text.contains("Результаты по сложности"));
            assertTrue(text.contains("Пропущено"));
            assertTrue(text.contains("Пропущен"));
            assertTrue(text.contains("Разбор вопросов"));
            assertTrue(text.contains("Эталонный ответ 2"));
            assertTrue(text.contains("Не объяснил устройство кучи"));
            assertTrue(text.contains("Рекомендую на Middle"));
        }
    }

    @Test
    void overwritesExistingFile() throws IOException {
        try (Fixtures fixtures = new Fixtures()) {
            Topic topic = fixtures.topicWithQuestions("SQL", 1);
            InterviewSession session = fixtures.interviews.startTopicInterview("Анна", topic.id(),
                    InterviewMode.REVIEWER);
            InterviewReport report = fixtures.interviews.complete(session.interview().id(), "");

            Path target = directory.resolve("report.pdf");
            Files.writeString(target, "черновик");

            new PdfReportExporter().export(report, target);

            assertEquals("%PDF", new String(Files.readAllBytes(target), 0, 4, StandardCharsets.US_ASCII));
        }
    }

    @Test
    void exportsInProgressInterviewAsIncomplete() throws IOException {
        try (Fixtures fixtures = new Fixtures()) {
            Topic topic = fixtures.topicWithQuestions("Java Core", 2);
            InterviewSession session = fixtures.interviews.startTopicInterview("Мария Иванова", topic.id(),
                    InterviewMode.SELF);
            fixtures.interviews.setVerdict(session.items().get(0), Verdict.PASS);
            InterviewReport report = fixtures.reports.build(session.interview().id());

            Path target = directory.resolve("in-progress.pdf");
            new PdfReportExporter().export(report, target);

            String text = extractText(target);
            assertTrue(text.contains("Собеседование ещё не завершено"));
            assertTrue(text.contains("Итоговый вывод пока преждевременен"));
            assertTrue(text.contains("Без оценки"));
        }
    }

    private String extractText(Path target) throws IOException {
        try (PdfReader reader = new PdfReader(target.toString())) {
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            StringBuilder text = new StringBuilder();
            for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                text.append(extractor.getTextFromPage(page)).append('\n');
            }
            return text.toString();
        }
    }
}
