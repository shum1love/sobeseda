package com.sobeseda.model;

import java.util.List;

public record InterviewSession(
        Interview interview,
        List<InterviewItem> items) {
}
