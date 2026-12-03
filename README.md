# Declarative agentic agents no longer run as Quarkus Flow workflows

Reproducer: with `quarkus-flow-langchain4j`, an agentic system declared with `@SequenceAgent` / `@ParallelAgent`
is expected to run as Quarkus Flow workflows. Since LangChain4j `1.24.0` it no longer does: the declarative
agents are built and run entirely by LangChain4j, and no Flow workflow instance starts.

The same composition built programmatically (`AgenticServices.sequenceBuilder()` / `parallelBuilder()`)
still runs on Quarkus Flow, so the Flow integration itself works: only the declarative path bypasses it.

## Branches

| Branch | Quarkus Flow | Quarkus | quarkus-langchain4j | LangChain4j agentic | Result |
|---|---|---|---|---|---|
| `quarkus-flow-1.4.0` | `1.4.0` | `3.40.1.1` | `1.15.1` | `1.23.0-beta33` | both tests pass |
| `quarkus-flow-2.0.0-SNAPSHOT` | `2.0.0-SNAPSHOT` | `4.0.1` | `2.0.0` | `1.24.0-beta34` | declarative test fails |

The only differences between the branches are the versions in `pom.xml` and the package of the Flow
`WorkflowExecutionListener` (`io.serverlessworkflow.impl.lifecycle` → `cloud.openworkflow.sdk.impl.lifecycle`).

## Build Quarkus Flow 2.0.0-SNAPSHOT first

The `quarkus-flow-2.0.0-SNAPSHOT` branch needs Quarkus Flow on Quarkus 4 / LangChain4j 1.24. That
migration ([#1171](https://github.com/quarkiverse/quarkus-flow/issues/1171)) only exists on the
[`fjtirado/quarkus-flow` `Fix_#1171`](https://github.com/fjtirado/quarkus-flow/tree/Fix_%231171) branch, so build
and install it into your local Maven repository first. Use the fixed commit below: the branch may still change.

```shell
git clone https://github.com/fjtirado/quarkus-flow.git
cd quarkus-flow
git checkout 79d43b25  # Fix_#1171
./mvnw install -pl bom,langchain4j/deployment -am -DskipTests
```

> [!WARNING]
> Do not use the published `io.quarkiverse.flow:*:2.0.0-SNAPSHOT` from the Maven Central snapshots repository.
> It is built from `quarkiverse/quarkus-flow` `main`, which is still on Quarkus 3 and the
> `io.serverlessworkflow` packages, so this branch does not compile against it. Run the branch with `-nsu`
> (`--no-snapshot-updates`) so Maven keeps the snapshot you built locally instead of replacing it with a newer
> remote one.

## Run

```shell
git switch quarkus-flow-1.4.0          && ./mvnw test        # passes
git switch quarkus-flow-2.0.0-SNAPSHOT && ./mvnw -nsu test   # declarative test fails
```

No real model is called: `OllamaMock` (WireMock) answers every chat request.

## What the test does

`IntakeAgents` declares `sequence(classify, parallel(details, summary))`. `AgenticOnFlowTest` runs it twice and
uses a Flow `WorkflowExecutionListener` (`FlowWorkflowRecorder`) to record the Flow workflow instances that start.
Both ways must start two instances, one for the sequence and one for the nested parallel:

- `declarative_sequence_and_parallel_agents_run_as_flow_workflows`: calls the injected `IntakeAgents` bean.
- `programmatic_sequence_and_parallel_agents_run_as_flow_workflows`: builds the same composition with
  `AgenticServices.sequenceBuilder()` / `parallelBuilder()`. This is the control.

## Root cause

[langchain4j/langchain4j#6967](https://github.com/langchain4j/langchain4j/pull/6967) ("Introduce helper objects
for declarative agents and full CDI support", released in `1.24.0`) changed how `AgenticServices` builds the
declarative agents. They used to go through the `WorkflowAgentsBuilder` SPI, which `quarkus-flow-langchain4j`
implements with `FlowAgentsBuilder`:

```java
// 1.23.0
var builder = sequenceBuilder(agentServiceClass)  // -> WorkflowAgentsBuilder SPI -> FlowAgentsBuilder
```

They now instantiate LangChain4j's own implementations directly:

```java
// 1.24.0
var builder = new SequentialAgentServiceImpl<>(agentServiceClass, agentMethod, agentConfigurator.helperObjects(...))
```

The same change applies to `@ParallelAgent`, `@LoopAgent`, `@ConditionalAgent` and `@ParallelMapperAgent`.
The programmatic `AgenticServices.sequenceBuilder()` still delegates to the SPI. As of `1.24.1` and `main`, the
declarative path still bypasses it.
