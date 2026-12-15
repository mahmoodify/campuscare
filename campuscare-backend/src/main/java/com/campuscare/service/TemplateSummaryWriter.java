package com.campuscare.service;

import com.campuscare.domain.SummarySource;
import com.campuscare.rules.ReportFact;
import com.campuscare.rules.SummaryComposer;
import java.util.List;
import org.springframework.stereotype.Service;

/** Plain summary built from the numbers (FR-11 fallback). Marked FALLBACK because no AI wrote it. */
@Service
public class TemplateSummaryWriter implements SummaryWriter {

    @Override
    public Written write(List<ReportFact> weekFacts) {
        return new Written(SummaryComposer.compose(weekFacts), SummarySource.FALLBACK);
    }
}
