package com.github.kostyasha.yad.strategy;

import com.github.kostyasha.yad.DockerCloud;
import com.github.kostyasha.yad.DockerComputer;
import com.github.kostyasha.yad.DockerConnector;
import com.github.kostyasha.yad.DockerSlave;
import com.github.kostyasha.yad.DockerSlaveTemplate;
import com.github.kostyasha.yad.launcher.DockerComputerJNLPLauncher;
import com.github.kostyasha.yad.launcher.NoOpDelegatingComputerLauncher;
import com.github.kostyasha.yad_docker_java.com.github.dockerjava.api.DockerClient;
import com.github.kostyasha.yad_docker_java.com.github.dockerjava.api.command.RemoveContainerCmd;
import com.github.kostyasha.yad_docker_java.com.github.dockerjava.api.command.StopContainerCmd;
import hudson.model.Computer;
import hudson.model.Queue;
import hudson.slaves.Cloud;
import hudson.slaves.RetentionStrategy;
import org.jenkinsci.plugins.cloudstats.CloudStatistics;
import org.jenkinsci.plugins.cloudstats.ProvisioningActivity;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;
import org.jvnet.hudson.test.junit.jupiter.WithLocalData;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Future;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.CoreMatchers.instanceOf;
import static org.hamcrest.CoreMatchers.notNullValue;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * @author Kanstantsin Shautsou
 */
@WithJenkins
public class DockerCloudRetentionStrategyTest {
    @WithLocalData
    @Test
    public void testConfig(JenkinsRule jenkinsRule) {
        final Cloud cloud = jenkinsRule.getInstance().getCloud("ff");
        assertThat(cloud, instanceOf(DockerCloud.class));

        final DockerCloud dockerCloud = (DockerCloud) cloud;
        final DockerSlaveTemplate template = dockerCloud.getTemplate("image");
        assertThat(template, notNullValue());

        final RetentionStrategy retentionStrategy = template.getRetentionStrategy();
        assertThat(retentionStrategy, instanceOf(DockerCloudRetentionStrategy.class));

        final DockerCloudRetentionStrategy strategy = (DockerCloudRetentionStrategy) retentionStrategy;
        assertThat(strategy.getIdleMinutes(), is(30));
    }

    @Test
    public void releasesQueueLockButKeepsNodeUntilCleanupFinishes(JenkinsRule jenkinsRule) throws Exception {
        DockerConnector connector = mock(DockerConnector.class);
        DockerClient client = mock(DockerClient.class);
        when(connector.getClient()).thenReturn(client);
        StopContainerCmd stop = mock(StopContainerCmd.class, RETURNS_SELF);
        RemoveContainerCmd remove = mock(RemoveContainerCmd.class, RETURNS_SELF);
        when(client.stopContainerCmd("container")).thenReturn(stop);
        when(client.removeContainerCmd("container")).thenReturn(remove);
        CountDownLatch stopping = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        doAnswer(invocation -> {
            stopping.countDown();
            release.await();
            return null;
        }).when(stop).exec();

        DockerCloudRetentionStrategy strategy = new DockerCloudRetentionStrategy(0);
        DockerSlaveTemplate template = new DockerSlaveTemplate();
        template.setRetentionStrategy(strategy);
        template.getDockerContainerLifecycle().setImage("agent:latest");
        jenkinsRule.jenkins.clouds.add(new DockerCloud("cloud", List.of(template), 1, connector));
        ProvisioningActivity.Id id = new ProvisioningActivity.Id("cloud", "agent:latest");
        ProvisioningActivity activity = CloudStatistics.ProvisioningListener.get().onStarted(id);
        DockerSlave node = new DockerSlave("agent", "",
                new NoOpDelegatingComputerLauncher(new DockerComputerJNLPLauncher()),
                "container", template, "cloud", id);
        CloudStatistics.ProvisioningListener.get().onComplete(id, node);
        jenkinsRule.jenkins.addNode(node);
        DockerComputer computer = (DockerComputer) node.toComputer();
        await().until(() -> computer.getIdleStartMilliseconds() < System.currentTimeMillis());

        Runnable check = () -> Queue.runWithLock(() -> strategy.check(computer));
        try {
            Future<?> firstCheck = Computer.threadPoolForRemoting.submit(check);
            assertTrue(stopping.await(10, SECONDS));
            firstCheck.get(10, SECONDS);
            // A second check must acquire the queue lock without starting another stop.
            Computer.threadPoolForRemoting.submit(check).get(10, SECONDS);
            assertFalse(computer.isAcceptingTasks());
            assertTrue(strategy.isAcceptingTasks(mock(DockerComputer.class)));
            assertSame(node, jenkinsRule.jenkins.getNode("agent"));
            assertNotEquals(ProvisioningActivity.Phase.COMPLETED, activity.getCurrentPhase());
            verify(remove, never()).exec();
        } finally {
            release.countDown();
        }

        await().until(() -> jenkinsRule.jenkins.getNode("agent") == null);
        verify(stop).exec();
        verify(remove).exec();
        assertEquals(ProvisioningActivity.Phase.COMPLETED, activity.getCurrentPhase());
    }

    @Test
    public void retriesTerminationOfAnAlreadySuspendedComputer(JenkinsRule jenkinsRule) throws Exception {
        DockerCloudRetentionStrategy strategy = new DockerCloudRetentionStrategy(0);
        DockerComputer computer = mock(DockerComputer.class);
        DockerSlave node = mock(DockerSlave.class);
        when(computer.getNode()).thenReturn(node);
        when(computer.isIdle()).thenReturn(true);
        when(computer.isAcceptingTasks()).thenReturn(false);
        doThrow(new IOException("first attempt")).doNothing().when(node).terminate();

        Queue.runWithLock(() -> strategy.check(computer));
        await().until(() -> strategy.isAcceptingTasks(computer));
        verify(node).terminate();
        Queue.runWithLock(() -> strategy.check(computer));
        await().until(() -> strategy.isAcceptingTasks(computer));
        verify(node, times(2)).terminate();
        verify(computer, never()).setAcceptingTasks(true);
    }
}
