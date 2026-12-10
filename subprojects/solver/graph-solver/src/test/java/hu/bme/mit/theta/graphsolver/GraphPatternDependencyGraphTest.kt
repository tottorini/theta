/*
 *  Copyright 2026 Budapest University of Technology and Economics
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
package hu.bme.mit.theta.graphsolver

import hu.bme.mit.theta.graphsolver.patterns.patterns.BasicRelation
import hu.bme.mit.theta.graphsolver.patterns.patterns.Sequence
import hu.bme.mit.theta.graphsolver.patterns.patterns.Union
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GraphPatternDependencyGraphTest {

  @Test
  fun `extracts dependencies and orders prerequisites first`() {
    val bob = Union(BasicRelation("rfi"), BasicRelation("co")).apply { patternName = "bob" }
    val combined = Sequence(bob, BasicRelation("fr")).apply { patternName = "combined" }

    val graph = GraphPatternDependencyGraph.fromPatterns(listOf(combined, bob))

    assertEquals(setOf("rfi", "co"), graph.dependenciesOf("bob"))
    assertEquals(setOf("bob", "fr"), graph.dependenciesOf("combined"))

    val ordered = graph.topologicalOrder().flatten()
    assertTrue(ordered.indexOf("rfi") < ordered.indexOf("bob"))
    assertTrue(ordered.indexOf("co") < ordered.indexOf("bob"))
    assertTrue(ordered.indexOf("bob") < ordered.indexOf("combined"))
    assertTrue(ordered.indexOf("fr") < ordered.indexOf("combined"))
  }

  @Test
  fun `preserves the base relation dependency of an alias`() {
    val alias = BasicRelation("po").apply { patternName = "myPo" }

    val graph = GraphPatternDependencyGraph.fromPatterns(listOf(alias))

    assertEquals(setOf("po"), graph.dependenciesOf("myPo"))
    val ordered = graph.topologicalOrder().flatten()
    assertTrue(ordered.indexOf("po") < ordered.indexOf("myPo"))
  }

  @Test
  fun `groups cycles and orders the component graph`() {
    val graph =
      GraphPatternDependencyGraph.fromDependencies(
        linkedMapOf(
          "bob" to setOf("po"),
          "po" to setOf("bob"),
          "final" to setOf("base", "bob"),
          "base" to emptySet(),
        )
      )

    val components = graph.stronglyConnectedComponents()
    assertTrue(components.contains(setOf("bob", "po")))
    assertTrue(components.contains(setOf("final")))
    assertTrue(components.contains(setOf("base")))

    val ordered = graph.topologicalOrder()
    assertTrue(ordered.indexOf(setOf("bob", "po")) < ordered.indexOf(setOf("final")))
    assertTrue(ordered.indexOf(setOf("base")) < ordered.indexOf(setOf("final")))
  }
}
