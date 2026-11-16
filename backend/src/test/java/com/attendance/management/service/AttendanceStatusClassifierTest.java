package com.attendance.management.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AttendanceStatusClassifierTest {

    private final AttendanceStatusClassifier classifier = new AttendanceStatusClassifier();

    @Test
    void categorizesOnlyStatusesThatExistInTheDatabase() {
        assertThat(classifier.categorize("FullDay")).isEqualTo(AttendanceStatusClassifier.Category.PRESENT);
        assertThat(classifier.categorize("present")).isEqualTo(AttendanceStatusClassifier.Category.PRESENT);
        assertThat(classifier.categorize(" HalfDay ")).isEqualTo(AttendanceStatusClassifier.Category.HALF_DAY);
        assertThat(classifier.categorize("StartedWork")).isEqualTo(AttendanceStatusClassifier.Category.IN_PROGRESS);
        assertThat(classifier.categorize("Absent")).isEqualTo(AttendanceStatusClassifier.Category.ABSENT);
        assertThat(classifier.categorize(null)).isEqualTo(AttendanceStatusClassifier.Category.NOT_MARKED);
        assertThat(classifier.categorize("   ")).isEqualTo(AttendanceStatusClassifier.Category.NOT_MARKED);
    }

    @Test
    void neverReclassifiesUnknownStatuses() {
        AttendanceStatusClassifier.Category category = classifier.categorize("LeaveWithoutPay");

        assertThat(category).isEqualTo(AttendanceStatusClassifier.Category.UNKNOWN);
        assertThat(category.countsAsPresent()).isFalse();
    }

    @Test
    void presentCategoryIncludesHalfDayAndStartedWork() {
        assertThat(AttendanceStatusClassifier.Category.PRESENT.countsAsPresent()).isTrue();
        assertThat(AttendanceStatusClassifier.Category.HALF_DAY.countsAsPresent()).isTrue();
        assertThat(AttendanceStatusClassifier.Category.IN_PROGRESS.countsAsPresent()).isTrue();
        assertThat(AttendanceStatusClassifier.Category.ABSENT.countsAsPresent()).isFalse();
        assertThat(AttendanceStatusClassifier.Category.NOT_MARKED.countsAsPresent()).isFalse();
        assertThat(AttendanceStatusClassifier.Category.UNKNOWN.countsAsPresent()).isFalse();
    }

    @Test
    void labelsBlankStatusesAsNotMarked() {
        assertThat(classifier.label(null)).isEqualTo("Not marked");
        assertThat(classifier.label("  ")).isEqualTo("Not marked");
        assertThat(classifier.label(" FullDay ")).isEqualTo("FullDay");
    }
}
