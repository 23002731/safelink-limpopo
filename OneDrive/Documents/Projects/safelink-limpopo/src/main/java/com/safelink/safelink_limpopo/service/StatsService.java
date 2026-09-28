package com.safelink.safelink_limpopo.service;

import com.safelink.safelink_limpopo.dto.StatsResponse;
import com.safelink.safelink_limpopo.dto.StatsResponse.Row;
import com.safelink.safelink_limpopo.entity.IncidentStatus;
import com.safelink.safelink_limpopo.entity.IncidentType;
import com.safelink.safelink_limpopo.entity.MissingPersonStatus;
import com.safelink.safelink_limpopo.repository.IncidentRepository;
import com.safelink.safelink_limpopo.repository.MissingPersonCaseRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * Builds the public statistics. It only COUNTS rows. It never reads a name or a place,
 * so nothing personal can end up in the answer.
 */
@Service
public class StatsService {

    // Incident types that are counted in the totals but never listed by themselves.
    // (The type does not exist yet; the check is by name so it keeps working when it is added.)
    public static final String HIDDEN_TYPE = "SCHOOL_SAFETY";

    @Autowired private IncidentRepository incidentRepository;
    @Autowired private MissingPersonCaseRepository missingPersonRepository;

    public StatsResponse build() {
        long incidents = incidentRepository.count();
        long cases = missingPersonRepository.count();

        // By type: every incident type except the hidden one, then the missing person cases
        List<Row> byType = new ArrayList<>();
        for (IncidentType type : IncidentType.values()) {
            if (!HIDDEN_TYPE.equals(type.name())) {
                byType.add(Row.of(type.name(), incidentRepository.countByIncidentType(type)));
            }
        }
        byType.add(Row.of("MISSING_PERSON_CASE", cases));

        // By status (incidents)
        List<Row> byStatus = new ArrayList<>();
        for (IncidentStatus status : IncidentStatus.values()) {
            byStatus.add(Row.of(status.name(), incidentRepository.countByStatus(status)));
        }

        // The last 6 months, oldest first, this month last. Incidents and missing person cases together.
        List<Row> perMonth = new ArrayList<>();
        for (int back = 5; back >= 0; back--) {
            YearMonth month = YearMonth.now().minusMonths(back);
            LocalDateTime from = month.atDay(1).atStartOfDay();
            LocalDateTime to = month.plusMonths(1).atDay(1).atStartOfDay();
            long count = incidentRepository.countByDateTimeReportedGreaterThanEqualAndDateTimeReportedLessThan(from, to)
                    + missingPersonRepository.countByDateReportedGreaterThanEqualAndDateReportedLessThan(from, to);
            perMonth.add(Row.of(month.toString(), count));
        }

        // Missing persons: still missing versus found safe. Other outcomes are not listed at all.
        List<Row> missing = List.of(
                Row.of("STILL_MISSING", missingPersonRepository.countByStatus(MissingPersonStatus.MISSING)),
                Row.of("FOUND_SAFE", missingPersonRepository.countByStatus(MissingPersonStatus.FOUND_SAFE)));

        return new StatsResponse(
                "Community-submitted reports, not official crime statistics. Some are unverified.",
                Row.of("TOTAL", incidents + cases), byType, byStatus, perMonth, missing);
    }
}
