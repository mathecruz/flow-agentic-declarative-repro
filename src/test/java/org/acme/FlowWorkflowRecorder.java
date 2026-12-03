package org.acme;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import jakarta.inject.Singleton;

import cloud.openworkflow.sdk.impl.lifecycle.WorkflowExecutionListener;
import cloud.openworkflow.sdk.impl.lifecycle.WorkflowStartedEvent;

/**
 * Records the name of every Quarkus Flow workflow instance that starts.
 */
@Singleton
public class FlowWorkflowRecorder implements WorkflowExecutionListener {

    private final List<String> started = new CopyOnWriteArrayList<>();

    @Override
    public void onWorkflowStarted(WorkflowStartedEvent ev) {
        started.add(ev.workflowContext().definition().workflow().getDocument().getName());
    }

    public List<String> started() {
        return List.copyOf(started);
    }

    public void reset() {
        started.clear();
    }
}
