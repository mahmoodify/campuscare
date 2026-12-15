package com.campuscare.service;

import com.campuscare.domain.Report;
import com.campuscare.domain.Role;
import com.campuscare.domain.WeeklySummary;
import com.campuscare.dto.SummaryDto;
import com.campuscare.repository.ReportRepository;
import com.campuscare.repository.WeeklySummaryRepository;
import com.campuscare.rules.ReportFact;
import com.campuscare.security.CurrentUser;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** FR-10: weekly summaries for administrators. */
@Service
public class SummaryService {

    private final WeeklySummaryRepository summaries;
    private final ReportRepository reports;
    private final SummaryWriter writer;
    private final CurrentUser currentUser;
    private final Clock clock;

    public SummaryService(WeeklySummaryRepository summaries, ReportRepository reports, SummaryWriter writer,
                          CurrentUser currentUser, Clock clock) {
        this.summaries = summaries;
        this.reports = reports;
        this.writer = writer;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<SummaryDto> list() {
        currentUser.requireAnyRole(Role.ADMIN);
        return summaries.findAllByOrderByGeneratedAtDescIdDesc().stream().map(SummaryDto::from).toList();
    }

    /** Creates a summary of the last seven days. */
    @Transactional
    public SummaryDto generate() {
        currentUser.requireAnyRole(Role.ADMIN);
        Instant end = clock.instant();
        Instant start = end.minus(Duration.ofDays(7));
        return SummaryDto.from(summaries.save(createFor(start, end, end)));
    }

    /** Builds (does not save) the summary for reports created between start and end. */
    WeeklySummary createFor(Instant start, Instant end, Instant generatedAt) {
        Specification<Report> inWeek = (root, query, cb) -> cb.between(root.get("createdAt"), start, end);
        List<ReportFact> facts = reports.findAll(inWeek).stream().map(Facts::of).toList();
        SummaryWriter.Written written = writer.write(facts);
        var draft = written.draft();
        return new WeeklySummary(start, end, generatedAt, written.source(), draft.headline(), draft.highlights(),
                draft.reports(), draft.resolved(), draft.open());
    }
}
