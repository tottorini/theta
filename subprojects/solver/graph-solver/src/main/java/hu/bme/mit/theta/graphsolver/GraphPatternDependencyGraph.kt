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

import hu.bme.mit.theta.graphsolver.patterns.patterns.*

/**
 * Dependencies between named graph patterns. An edge `A -> B` means that `A` uses `B`;
 * [topologicalOrder] therefore returns dependencies before their users.
 */
class GraphPatternDependencyGraph
private constructor(private val dependencies: Map<String, Set<String>>) {

  val relations: Set<String>
    get() = dependencies.keys

  fun dependenciesOf(relation: String): Set<String> = dependencies[relation].orEmpty()

  fun stronglyConnectedComponents(): List<Set<String>> {
    var nextIndex = 0
    val indices = HashMap<String, Int>()
    val lowLinks = HashMap<String, Int>()
    val stack = ArrayList<String>()
    val onStack = HashSet<String>()
    val components = ArrayList<Set<String>>()

    // INNER FUNCTION: Tarjan's algorithm for finding strongly connected components
    fun connect(relation: String) {
      indices[relation] = nextIndex
      lowLinks[relation] = nextIndex
      nextIndex++
      stack.add(relation)
      onStack.add(relation)

      for (dependency in dependencies.getValue(relation)) {
        if (dependency !in indices) {
          connect(dependency)
          lowLinks[relation] = minOf(lowLinks.getValue(relation), lowLinks.getValue(dependency))
        } else if (dependency in onStack) {
          lowLinks[relation] = minOf(lowLinks.getValue(relation), indices.getValue(dependency))
        }
      }

      if (lowLinks.getValue(relation) == indices.getValue(relation)) {
        val component = linkedSetOf<String>()
        do {
          val member = stack.removeAt(stack.lastIndex)
          onStack.remove(member)
          component.add(member)
        } while (member != relation)
        components.add(component)
      }
    }

    dependencies.keys.forEach { if (it !in indices) connect(it) }

    return components
  }

  fun topologicalOrder(): List<Set<String>> {
    val components = stronglyConnectedComponents()
    val componentOf = HashMap<String, Int>()
    components.forEachIndexed { index, component -> component.forEach { componentOf[it] = index } }

    val visited = HashSet<Int>()
    val ordered = ArrayList<Set<String>>()

    fun visit(componentIndex: Int) {
      if (!visited.add(componentIndex)) return
      components[componentIndex]
        .flatMap { dependencies.getValue(it) }
        .map { componentOf.getValue(it) }
        .distinct()
        .forEach(::visit)
      ordered.add(components[componentIndex])
    }

    components.indices.forEach(::visit)
    return ordered
  }

  companion object {

    @JvmStatic
    fun fromPatterns(patterns: Collection<GraphPattern>): GraphPatternDependencyGraph {
      val definitions =
        patterns.filter { it.patternName != null }.associate { it.patternName!! to it }
      return fromDefinitions(definitions)
    }

    @JvmStatic
    fun fromDefinitions(definitions: Map<String, GraphPattern>): GraphPatternDependencyGraph {
      val dependencies = LinkedHashMap<String, MutableSet<String>>()
      definitions.keys.sorted().forEach { dependencies[it] = linkedSetOf() }

      fun addDependencies(owner: String, pattern: GraphPattern, isRoot: Boolean) {
        if (!isRoot && pattern.patternName != null) {
          dependencies.getValue(owner).add(pattern.patternName!!)
          return
        }

        if (isRoot && pattern.patternName != null && pattern.patternName != owner) {
          dependencies.getValue(owner).add(pattern.patternName!!)
          return
        }

        if (isRoot) {
          when (pattern) {
            is BasicRelation ->
              if (pattern.name != owner) dependencies.getValue(owner).add(pattern.name)
            is BasicEventSet ->
              if (pattern.name != owner) dependencies.getValue(owner).add(pattern.name)
            else -> Unit
          }
        }

        pattern.children().forEach { addDependencies(owner, it, false) }
      }

      definitions.forEach { (name, definition) -> addDependencies(name, definition, true) }

      val allRelations = dependencies.keys + dependencies.values.flatten()
      val normalized = LinkedHashMap<String, Set<String>>()
      allRelations.sorted().forEach { relation ->
        normalized[relation] = dependencies[relation]?.toSortedSet() ?: emptySet()
      }
      return GraphPatternDependencyGraph(normalized)
    }

    internal fun fromDependencies(dependencies: Map<String, Set<String>>) =
      GraphPatternDependencyGraph(
        (dependencies.keys + dependencies.values.flatten()).sorted().associateWith {
          dependencies[it].orEmpty().toSortedSet()
        }
      )
  }
}

// Just for readability it is not a private function, but it is only used internally in this file.
private fun GraphPattern.children(): List<GraphPattern> =
  when (this) {
    is CartesianProduct -> listOf(op1, op2)
    is Complement -> listOf(op)
    is ComplementNode -> listOf(op)
    is Difference -> listOf(op1, op2)
    is DifferenceNode -> listOf(op1, op2)
    is Domain -> listOf(op)
    EmptyRel,
    EmptySet,
    is BasicRelation,
    is BasicEventSet -> emptyList()
    is IdentityClosure -> listOf(op)
    is Intersection -> listOf(op1, op2)
    is IntersectionNode -> listOf(op1, op2)
    is Inverse -> listOf(op)
    is Range -> listOf(op)
    is ReflexiveTransitiveClosure -> listOf(op)
    is Self -> listOf(op)
    is Sequence -> listOf(op1, op2)
    is Toid -> listOf(op)
    is TransitiveClosure -> listOf(op)
    is Union -> listOf(op1, op2)
    is UnionNode -> listOf(op1, op2)
  }
