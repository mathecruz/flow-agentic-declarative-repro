package org.acme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.Map;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.langchain4j.agentic.AgenticServices;
import dev.langchain4j.agentic.UntypedAgent;
import dev.langchain4j.model.chat.ChatModel;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;

/**
 * The same {@code sequence(classify, parallel(details, summary))} composition, built two ways. Both must run as two
 * Quarkus Flow workflows: one for the sequence and one for the nested parallel.
 */
@QuarkusTest
@QuarkusTestResource(OllamaMock.class)
class AgenticOnFlowTest {

    private static final String EMAIL = "My car was stolen.";

    @Inject
    IntakeAgents declarativeAgents;

    @Inject
    ChatModel chatModel;

    @Inject
    FlowWorkflowRecorder recorder;

    @BeforeEach
    void reset() {
        recorder.reset();
    }

    @Test
    @DisplayName("declarative_sequence_and_parallel_agents_run_as_flow_workflows")
    void declarative_sequence_and_parallel_agents_run_as_flow_workflows() {
        // @SequenceAgent / @ParallelAgent interface, injected as a CDI bean
        declarativeAgents.process(EMAIL);

        assertTwoFlowWorkflowsStarted();
    }

    @Test
    @DisplayName("programmatic_sequence_and_parallel_agents_run_as_flow_workflows")
    void programmatic_sequence_and_parallel_agents_run_as_flow_workflows() {
        // Same composition through AgenticServices.sequenceBuilder() / parallelBuilder()
        var classifier = AgenticServices.agentBuilder(IntakeAgents.ClassifierAgent.class).chatModel(chatModel).build();
        var details = AgenticServices.agentBuilder(IntakeAgents.DetailsAgent.class).chatModel(chatModel).build();
        var summary = AgenticServices.agentBuilder(IntakeAgents.SummaryAgent.class).chatModel(chatModel).build();
        UntypedAgent extraction = AgenticServices.parallelBuilder()
                .subAgents(details, summary)
                .outputKey("summary")
                .build();
        UntypedAgent intake = AgenticServices.sequenceBuilder()
                .subAgents(classifier, extraction)
                .outputKey("summary")
                .build();

        intake.invoke(Map.of("email", EMAIL));

        assertTwoFlowWorkflowsStarted();
    }

    private void assertTwoFlowWorkflowsStarted() {
        await().atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> assertThat(recorder.started())
                        .as("Quarkus Flow workflow instances started (sequence + nested parallel)")
                        .hasSize(2));
    }
}
