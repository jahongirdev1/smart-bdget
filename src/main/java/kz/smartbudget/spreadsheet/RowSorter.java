package kz.smartbudget.spreadsheet;

import jakarta.validation.Validator;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/** Splits imported rows into new records, repeats and rejects with the same bean validation as the manual forms. */
@Component
public class RowSorter {

    /** {@code invalidFields} marks problems found while reading the row, before bean validation. */
    public record Candidate<F>(int lineNumber, F form, Set<String> invalidFields) {

        public Candidate(int lineNumber, F form) {
            this(lineNumber, form, Set.of());
        }
    }

    public record Sorted<F>(List<F> accepted, ImportReport report) {
    }

    private final Validator validator;

    public RowSorter(Validator validator) {
        this.validator = validator;
    }

    /** A repeat has an identity already in {@code knownIdentities} or earlier in the same file. */
    public <F> Sorted<F> sortRows(List<Candidate<F>> candidates, Set<String> knownIdentities,
                                  Function<F, String> identity) {
        Set<String> seen = new HashSet<>(knownIdentities);
        List<F> accepted = new ArrayList<>();
        List<Integer> duplicates = new ArrayList<>();
        List<ImportReport.RejectedRow> rejected = new ArrayList<>();
        for (Candidate<F> candidate : candidates) {
            Set<String> invalid = Stream.concat(candidate.invalidFields().stream(),
                            validator.validate(candidate.form()).stream()
                                    .map(violation -> violation.getPropertyPath().toString()))
                    .collect(Collectors.toCollection(TreeSet::new));
            if (!invalid.isEmpty()) {
                rejected.add(new ImportReport.RejectedRow(candidate.lineNumber(), invalid));
            } else if (!seen.add(identity.apply(candidate.form()))) {
                duplicates.add(candidate.lineNumber());
            } else {
                accepted.add(candidate.form());
            }
        }
        return new Sorted<>(accepted, new ImportReport(accepted.size(), duplicates, rejected));
    }
}
