package com.campuscare.rules;

import java.util.List;

public record SummaryDraft(String headline, List<String> highlights, int reports, int resolved, int open) {}
