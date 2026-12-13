package io.github.glw011.ffnn.app.document;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NameValidatorTest {
    @Test
    void acceptsAllowedNames() {
        for (String ok : new String[] {"L0", "my network", "net-2_b", "A".repeat(40)}) {
            assertThat(NameValidator.problem(ok)).as(ok).isEmpty();
        }
    }

    @Test
    void explainsEachProblem() {
        assertThat(NameValidator.problem("")).contains("Give your network a name.");
        assertThat(NameValidator.problem("A".repeat(41))).get().asString().contains("at most 40").contains("41");
        assertThat(NameValidator.problem("   ")).get().asString().contains("at least one letter");
        assertThat(NameValidator.problem(" net")).get().asString().contains("start or end with a space");
        assertThat(NameValidator.problem("my/net")).get().asString().contains("Remove the '/'");
        assertThat(NameValidator.problem("café")).get().asString().contains("'é'");
    }
}
