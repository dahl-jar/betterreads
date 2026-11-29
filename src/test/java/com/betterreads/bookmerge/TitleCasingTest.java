package com.betterreads.bookmerge;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class TitleCasingTest {

    private static final String ENGLISH = "en";

    private static final String FRENCH = "fr";

    private static final String NORTHWEST_ANGLE = "Northwest Angle";

    private static final String GONE_BUT_NOT_FORGOTTEN = "Gone, But Not Forgotten";

    private static Arguments lowercased(final String lowercase, final String expected) {
        return Arguments.of(lowercase, List.of(), ENGLISH, expected);
    }

    private static Arguments unchanged(final String title, final List<String> alternatives, final String language) {
        return Arguments.of(title, alternatives, language, title);
    }

    static Stream<Arguments> titleCasings() {
        return Stream.of(
            lowercased("Fish out of water", "Fish Out of Water"),
            lowercased("Sleeping with the fishes", "Sleeping with the Fishes"),
            lowercased("a tale worth fighting for", "A Tale Worth Fighting For"),
            lowercased("Fear of, and for, the dark", "Fear of, and for, the Dark"),
            lowercased("The night  is watching", "The Night  Is Watching"),
            lowercased("how I went from pop to pulpit", "How I Went From Pop to Pulpit"),
            lowercased("batman: the long halloween", "Batman: The Long Halloween"),
            Arguments.of("Northwest angle",
                List.of("Northwest Angle: A Novel", "NORTHWEST angle", NORTHWEST_ANGLE), FRENCH, NORTHWEST_ANGLE),
            Arguments.of(NORTHWEST_ANGLE, List.of("Northwest ANGLE"), FRENCH, NORTHWEST_ANGLE),
            Arguments.of("Gone, but not forgotten", List.of(GONE_BUT_NOT_FORGOTTEN), ENGLISH,
                GONE_BUT_NOT_FORGOTTEN),
            unchanged("iPhone for seniors", List.of(), ENGLISH),
            unchanged("a history of Iran", List.of(), ENGLISH),
            unchanged("La nuit des hiboux", List.of(), FRENCH),
            unchanged("Return of the King", List.of("RETURN OF THE KING"), FRENCH));
    }

    @ParameterizedTest(name = "\"{0}\" becomes \"{3}\"")
    @MethodSource("titleCasings")
    void shouldTitleCaseLowercaseEnglishTitle(
        final String title, final List<String> alternatives, final String language, final String expected) {
        assertThat(TitleCasing.capitalize(title, alternatives, language)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "\"{0}\" in {1} becomes \"{2}\"")
    @CsvSource(delimiter = '|', quoteCharacter = '`', nullValues = "NULL", value = {
        "RETURN OF THE KING | en | Return of the King",
        "BATMAN: THE LONG HALLOWEEN | en | Batman: The Long Halloween",
        "BATMAN:  THE LONG HALLOWEEN | en | Batman:  The Long Halloween",
        "WHAT DREAMS ARE MADE OF | en | What Dreams Are Made Of",
        "LES MISÉRABLES | en | Les Misérables",
        "V FOR VENDETTA | en | V for Vendetta",
        "WHY I WRITE | en | Why I Write",
        "STAR TREK 3 | en | Star Trek 3",
        "'SALEM'S LOT REVISITED | en | 'Salem's Lot Revisited",
        "20TH CENTURY BOYS | en | 20th Century Boys",
        "BATMAN - THE LONG HALLOWEEN | en | Batman - The Long Halloween",
        "WAR -- AND PEACE | en | War -- And Peace",
        "BATMAN – THE LONG HALLOWEEN | en | Batman – The Long Halloween",
        "BATMAN \u2014 THE LONG HALLOWEEN | en | Batman \u2014 The Long Halloween",
        "WHO GOES THERE? A NOVEL | en | Who Goes There? A Novel",
        "RUN! A NOVEL | en | Run! A Novel",
        "H.P. LOVECRAFT | en | H.P. Lovecraft",
        "B.P.R.D.: 1948 | en | B.P.R.D.: 1948",
        ".NET FOR BEGINNERS | en | .NET for Beginners",
        "MAYFLOWER II | en | Mayflower II",
        "NECROSCOPE III: THE SOURCE | en | Necroscope III: The Source",
        "BATGIRL VOL. 2: TO THE DEATH | en | Batgirl Vol. 2: To the Death",
        "WAIT... WHAT | en | Wait... What",
        "iPhone for seniors | en | iPhone for seniors",
        "IT | en | IT",
        "JLA | en | JLA",
        "` JLA` | en | ` JLA`",
        "NOS4A2 | en | NOS4A2",
        "1984 | en | 1984",
        "1984 2001 | en | 1984 2001",
        "V | en | V",
        "S. | en | S.",
        "1Q84 | en | 1Q84",
        "The Hobbit | en | The Hobbit",
        "Война и мир | en | Война и мир",
        "新世界 世界 | en | 新世界 世界",
        "STRAßE MITTE | en | STRAßE MITTE",
        "LES MISÉRABLES | fr | LES MISÉRABLES",
        "LES MISÉRABLES | NULL | LES MISÉRABLES"
    })
    void shouldFixCaseOfAllCapsEnglishTitle(
        final String title, final @Nullable String language, final String expected) {
        assertThat(TitleCasing.fixAllCaps(title, language)).isEqualTo(expected);
    }
}
