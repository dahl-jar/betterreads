package com.betterreads.booksource;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CreditRoleTest {

    @ParameterizedTest
    @CsvSource({
        "Illustrator, ILLUSTRATOR",
        "Cover Artist, ILLUSTRATOR",
        "letterer, ILLUSTRATOR",
        "Editor / Contributor, EDITOR",
        "Translator, TRANSLATOR",
        "Narrator, NARRATOR",
        "writer of introduction, INTRODUCTION",
        "Foreword, INTRODUCTION",
        "Author, AUTHOR",
        "screenwriter, AUTHOR",
        "Contributor, OTHER",
        ", AUTHOR"
    })
    void shouldMapRoleText(final @Nullable String text, final CreditRole expected) {
        assertThat(CreditRole.fromSourceText(text)).isEqualTo(expected);
    }

    @Test
    void shouldListPrimaryRolesInSql() {
        final String expected = Arrays.stream(CreditRole.values())
            .filter(CreditRole::isPrimary)
            .map(role -> "'" + role.name() + "'")
            .collect(Collectors.joining(", ", "(", ")"));

        assertThat(CreditRole.PRIMARY_SQL).isEqualTo(expected);
    }
}
