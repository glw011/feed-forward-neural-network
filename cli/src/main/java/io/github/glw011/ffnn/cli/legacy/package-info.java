/**
 * Thin stand-ins for the classes the original command-line menus were written against (NetworkContainer,
 * NetworkConfig, NeuralNetwork, DataSet, DataSetType), built on the new {@code app}, {@code data} and
 * {@code engine} modules. They exist only so {@link io.github.glw011.ffnn.cli.NetworkCli} keeps compiling
 * (FR-90); the CLI itself is unfinished and not part of the GUI distribution.
 */
package io.github.glw011.ffnn.cli.legacy;
