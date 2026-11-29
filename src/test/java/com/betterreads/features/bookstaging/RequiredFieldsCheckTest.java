package com.betterreads.features.bookstaging;

import com.betterreads.booksource.SourceBook;
import com.betterreads.booksource.SourceBooks;
import com.betterreads.features.bookstaging.RequiredFieldsCheck.MissingFields;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class RequiredFieldsCheckTest {

    private static final String MISSING_TITLE = "title";

    private static final String MISSING_AUTHOR = "author";

    private static final String MISSING_COVER = "cover";

    private static final String MISSING_DESCRIPTION = "description";

    private static final String MISSING_YEAR = "year";

    private static final String MISSING_ISBN = "isbn";

    private final RequiredFieldsCheck requiredFields = new RequiredFieldsCheck();

    @ParameterizedTest(name = "{0}")
    @MethodSource("requiredFieldCases")
    @DisplayName("should report each required field as the one missing field when it is absent or too short")
    void shouldReportFieldWhenRequiredFieldAbsent(
        final String name, final UnaryOperator<SourceBook.Builder> change, final List<String> expectedMissing) {
        final SourceBook book = change.apply(complete()).build();

        final MissingFields result = requiredFields.check(book);

        assertThat(result.missing()).containsExactlyElementsOf(expectedMissing);
        assertThat(result.isReady()).isEqualTo(expectedMissing.isEmpty());
    }

    static Stream<Arguments> requiredFieldCases() {
        return Stream.of(
            arguments("complete book", (UnaryOperator<SourceBook.Builder>) b -> b, List.of()),
            arguments("no title", (UnaryOperator<SourceBook.Builder>) b -> b.title(null), List.of(MISSING_TITLE)),
            arguments("blank title", (UnaryOperator<SourceBook.Builder>) b -> b.title("   "),
                List.of(MISSING_TITLE)),
            arguments("no author", (UnaryOperator<SourceBook.Builder>) b -> b.authors(null),
                List.of(MISSING_AUTHOR)),
            arguments("empty author list", (UnaryOperator<SourceBook.Builder>) b -> b.authors(List.of()),
                List.of(MISSING_AUTHOR)),
            arguments("no cover", (UnaryOperator<SourceBook.Builder>) b -> b.coverUrl(null),
                List.of(MISSING_COVER)),
            arguments("no description", (UnaryOperator<SourceBook.Builder>) b -> b.description(null),
                List.of(MISSING_DESCRIPTION)),
            arguments("description of 19 characters",
                (UnaryOperator<SourceBook.Builder>) b -> b.description("Nineteen characters"),
                List.of(MISSING_DESCRIPTION)),
            arguments("description of 20 characters",
                (UnaryOperator<SourceBook.Builder>) b -> b.description("Twenty characters ok"), List.of()),
            arguments("description of 19 characters around spaces",
                (UnaryOperator<SourceBook.Builder>) b -> b.description("   Nineteen characters   "),
                List.of(MISSING_DESCRIPTION)),
            arguments("no year", (UnaryOperator<SourceBook.Builder>) b -> b.publicationYear(null),
                List.of(MISSING_YEAR)),
            arguments("no ISBN", (UnaryOperator<SourceBook.Builder>) b -> b.isbn13(null),
                List.of(MISSING_ISBN)));
    }

    private static SourceBook.Builder complete() {
        return SourceBooks.dune().toBuilder();
    }
}
