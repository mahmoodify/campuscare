package com.campuscare.service;

import com.campuscare.domain.SummarySource;
import com.campuscare.rules.ReportFact;
import com.campuscare.rules.SummaryDraft;
import java.util.List;

/** FR-10: writes the weekly summary text. The AI layer adds an implementation that uses GPT-4o-mini. */
public interface SummaryWriter {

    Written write(List<ReportFact> weekFacts);

    record Written(SummaryDraft draft, SummarySource source) {}
}
