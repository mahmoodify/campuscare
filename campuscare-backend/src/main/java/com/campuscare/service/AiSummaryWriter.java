package com.campuscare.service;

import com.campuscare.ai.AiSummary;
import com.campuscare.rules.ReportFact;
import java.util.List;

/** FR-10 with the language model. Falls back to the template inside AiSummary (FR-11). */
public class AiSummaryWriter implements SummaryWriter {

    private final AiSummary ai;

    public AiSummaryWriter(AiSummary ai) {
        this.ai = ai;
    }

    @Override
    public Written write(List<ReportFact> weekFacts) {
        return ai.write(weekFacts);
    }
}
