package com.github.kostyasha.yad;

import jenkins.model.Jenkins;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

import static com.github.kostyasha.yad.other.ConnectorType.NETTY;

/**
 * @author Kanstantsin Shautsou
 */
@WithJenkins
public class TaskStepTest {
    @Disabled
    @Test
    public void actionTask(JenkinsRule jRule) throws Exception {
        final Jenkins jenkins = jRule.getInstance();

        final DockerSlaveTemplate slaveTemplate = new DockerSlaveTemplate();

        slaveTemplate.setLabelString("docker-slave");

//        final DockerCloud dockerCloud = new DockerCloud("localTestCloud");

//        final DockerLabelAssignmentAction assignmentAction = new DockerLabelAssignmentAction("docker-slave");
        final DockerConnector dockerConnector = new DockerConnector("tcp://192.168.1.3:2376/");
        dockerConnector.setConnectorType(NETTY);

//        assignmentAction.setConnector(dockerConnector);

//        final Queue.WaitingItem waitingItem = jenkins.getQueue().schedule(new DockerTask(), 0, assignmentAction);

        jRule.waitUntilNoActivity();
    }
}
