package io.github.glw011.ffnn.gui.help;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.glw011.ffnn.app.AppConfig;
import io.github.glw011.ffnn.gui.support.Messages;

class GlossaryTest {
    final Glossary glossary = new Glossary(Messages.load(AppConfig.get()));

    /** FR-96: the words the glossary must explain. */
    static final List<String> REQUIRED = List.of("network", "neuron", "layer", "hidden", "inputOutput", "weight", "bias",
            "training", "epoch", "batch", "learningRate", "accuracy", "trial", "seed", "dataset", "trainVsTest", "overfitting");

    @Test
    void explainsEveryRequiredWord() {
        assertThat(glossary.entries()).extracting(Glossary.Entry::id).containsAll(REQUIRED);
    }

    @Test
    void everyWordHasANameAndAnExplanation() {
        for (Glossary.Entry e : glossary.entries()) {
            assertThat(e.term()).as(e.id()).doesNotStartWith("glossary.").isNotBlank();
            assertThat(e.text()).as(e.id()).doesNotStartWith("glossary.").hasSizeGreaterThan(40);
        }
        assertThat(glossary.entries()).extracting(Glossary.Entry::id).doesNotHaveDuplicates();
    }

    @Test
    void keepsSentencesShortForYoungReaders() {
        // A rough reading-level guard: no sentence longer than 35 words.
        for (Glossary.Entry e : glossary.entries()) {
            for (String sentence : e.text().split("[.!?]\\s+")) {
                assertThat(sentence.split("\\s+").length).as(e.id() + ": " + sentence).isLessThanOrEqualTo(35);
            }
        }
    }

    @Test
    void searchFindsNamesFirstThenMentions() {
        List<Glossary.Entry> hits = glossary.search("weight");
        assertThat(hits.get(0).id()).isEqualTo("weight");
        assertThat(hits).extracting(Glossary.Entry::id).contains("neuron", "learningRate");
        assertThat(glossary.search("")).hasSameSizeAs(glossary.entries());
        assertThat(glossary.search("zzz")).isEmpty();
    }
}
