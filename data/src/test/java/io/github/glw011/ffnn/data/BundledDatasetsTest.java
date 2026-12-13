package io.github.glw011.ffnn.data;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;

class BundledDatasetsTest {

    @Test
    void mnistHasTheExpectedShape() {
        long start = System.nanoTime();
        Dataset train = BundledDatasets.mnistTraining();
        Dataset test = BundledDatasets.mnistTest();
        double seconds = (System.nanoTime() - start) / 1e9;
        System.out.printf("Loaded MNIST training + test in %.2f s%n", seconds);

        assertThat(train.size()).isEqualTo(60_000);
        assertThat(test.size()).isEqualTo(10_000);
        for (Dataset d : new Dataset[] {train, test}) {
            assertThat(d.inputSize()).isEqualTo(784);
            assertThat(d.classCount()).isEqualTo(10);
            assertThat(d.meta().image()).contains(new ImageShape(28, 28));
        }
        assertThat(train.meta().role()).isEqualTo(DatasetRole.TRAINING);
        assertThat(test.meta().role()).isEqualTo(DatasetRole.TEST);
        // well-known first labels of the original files
        assertThat(train.label(0)).isEqualTo(5);
        assertThat(test.label(0)).isEqualTo(7);
        // every digit is present in roughly equal numbers
        int[] counts = new int[10];
        for (int i = 0; i < test.size(); i++) counts[test.label(i)]++;
        for (int c : counts) assertThat(c).isBetween(800, 1200);
        assertThat(seconds).as("load time (DA-4)").isLessThan(10);
    }

    @Test
    void loadsOnceEvenWhenRequestedConcurrently() throws Exception {
        var a = CompletableFuture.supplyAsync(BundledDatasets::mnistTest);
        var b = CompletableFuture.supplyAsync(BundledDatasets::mnistTest);
        assertThat(a.get()).isSameAs(b.get()).isSameAs(BundledDatasets.mnistTest());
    }

    @Test
    void attributionCreditsMnist() {
        assertThat(BundledDatasets.mnistAttribution()).contains("LeCun").contains("Attribution-Share Alike 3.0");
    }
}
