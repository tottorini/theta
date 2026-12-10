/*
 *  Copyright 2025 Budapest University of Technology and Economics
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package hu.bme.mit.theta.xcfa.cat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import hu.bme.mit.theta.cat.dsl.CatDslManager;
import hu.bme.mit.theta.cat.dsl.CatParseResult;
import hu.bme.mit.theta.graphsolver.GraphPatternDependencyGraph;
import hu.bme.mit.theta.graphsolver.compilers.DefaultGraphPatternCompiler;
import hu.bme.mit.theta.graphsolver.patterns.constraints.GraphConstraint;
import hu.bme.mit.theta.graphsolver.patterns.patterns.BasicEventSet;
import hu.bme.mit.theta.graphsolver.patterns.patterns.BasicRelation;
import hu.bme.mit.theta.graphsolver.patterns.patterns.GraphPattern;
import java.io.File;
import java.io.IOException;
import java.util.*;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

public class ParseTest {
    public String filepath;
    public int constraintNumber;
    public Set<String> allowedPrimitives;

    public static Collection<Object[]> data() {
        return Arrays.asList(
                new Object[][] {
                    {"/syntax-test/simple.cat", 3, Set.of("po", "rf")},
                    {"/syntax-test/function.cat", 2, Set.of("po", "rf")},
                    {"/syntax-test/procedure.cat", 2, Set.of("po", "rf")},
                    {"/syntax-test/include-test.cat", 5, Set.of("po", "rf")},
                    {"/sc.cat", 2, Set.of("po", "rf", "co", "rmw", "ext", "id")},
                    {"/aarch64.cat", 3, null},
                    {"/ppc.cat", 5, null},
                    {"/X86.cat", 3, null},
                    {"/svcomp.cat", 1, null},
                });
    }

    @MethodSource("data")
    @ParameterizedTest()
    public void test(String filepath, int constraintNumber, Set<String> allowedPrimitives)
            throws IOException {
        initParseTest(filepath, constraintNumber, allowedPrimitives);
        try {
            final Collection<GraphConstraint> mcm =
                    CatDslManager.createMCM(new File(getClass().getResource(filepath).getFile()));
            assertEquals(constraintNumber, mcm.size());
            if (allowedPrimitives != null) {
                Map<String, GraphPattern> basicElements = new LinkedHashMap<>();
                mcm.forEach(
                        c ->
                                c.accept(
                                        new DefaultGraphPatternCompiler<Void>() {
                                            @Override
                                            public Void compile(@NotNull BasicEventSet pattern) {
                                                basicElements.put(pattern.getName(), pattern);
                                                return super.compile(pattern);
                                            }

                                            @Override
                                            public Void compile(@NotNull BasicRelation pattern) {
                                                basicElements.put(
                                                        pattern.getPatternName(), pattern);
                                                return super.compile(pattern);
                                            }
                                        }));
                assertEquals(allowedPrimitives, basicElements.keySet());
            }
        } catch (IOException e) {
            throw new IOException(filepath, e);
        }
    }

    @Test
    public void testDependencyGraphFromCat() throws IOException {
        final File file = new File(getClass().getResource("/syntax-test/simple.cat").getFile());
        final CatParseResult result = CatDslManager.createCatParseResult(file);
        final GraphPatternDependencyGraph graph =
                GraphPatternDependencyGraph.fromDefinitions(result.getNamedRelations());

        assertEquals(3, result.getConstraints().size());
        assertEquals(Set.of("porf", "popoinv"), result.getNamedRelations().keySet());
        assertEquals(Set.of("po", "rf"), graph.dependenciesOf("porf"));
        assertEquals(Set.of("po"), graph.dependenciesOf("popoinv"));

        final List<String> ordered =
                graph.topologicalOrder().stream().flatMap(Set::stream).toList();
        assertTrue(ordered.indexOf("po") < ordered.indexOf("porf"));
        assertTrue(ordered.indexOf("rf") < ordered.indexOf("porf"));
        assertTrue(ordered.indexOf("po") < ordered.indexOf("popoinv"));
    }

    public void initParseTest(
            String filepath, int constraintNumber, Set<String> allowedPrimitives) {
        this.filepath = filepath;
        this.constraintNumber = constraintNumber;
        this.allowedPrimitives = allowedPrimitives;
    }
}
