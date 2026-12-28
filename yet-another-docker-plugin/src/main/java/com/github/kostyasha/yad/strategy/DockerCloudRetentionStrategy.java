package com.github.kostyasha.yad.strategy;

import hudson.Extension;
import hudson.model.Computer;
import hudson.slaves.AbstractCloudComputer;
import hudson.slaves.AbstractCloudSlave;
import hudson.slaves.CloudRetentionStrategy;
import hudson.slaves.RetentionStrategy;
import org.kohsuke.stapler.DataBoundConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.annotation.concurrent.GuardedBy;
import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;

import static java.util.concurrent.TimeUnit.MINUTES;

/**
 * {@link CloudRetentionStrategy} that has Descriptor and UI with description
 */
public class DockerCloudRetentionStrategy extends RetentionStrategy<AbstractCloudComputer> {
    private static final Logger LOG = LoggerFactory.getLogger(DockerCloudRetentionStrategy.class);
    private static final long serialVersionUID = 1L;

    // Templates can share a strategy across computers. Only block scheduling on the ones being terminated.
    private static final Set<AbstractCloudComputer<?>> TERMINATING = ConcurrentHashMap.newKeySet();

    private int idleMinutes = 0;

    @DataBoundConstructor
    public DockerCloudRetentionStrategy(int idleMinutes) {
        this.idleMinutes = idleMinutes;
    }

    public int getIdleMinutes() {
        return idleMinutes;
    }

    @Override
    public boolean isAcceptingTasks(AbstractCloudComputer c) {
        return !TERMINATING.contains(c);
    }

    @Override
    @GuardedBy("hudson.model.Queue.lock")
    public long check(final AbstractCloudComputer c) {
        final AbstractCloudSlave computerNode = c.getNode();
        if (c.isIdle() && computerNode != null) {
            final long idleMilliseconds = System.currentTimeMillis() - c.getIdleStartMilliseconds();
            if (idleMilliseconds > MINUTES.toMillis(idleMinutes) && TERMINATING.add(c)) {
                LOG.info("Disconnecting {}, after {} min timeout.", c.getName(), idleMinutes);
                try {
                    Computer.threadPoolForRemoting.execute(() -> terminate(c, computerNode));
                } catch (RejectedExecutionException e) {
                    TERMINATING.remove(c);
                    LOG.warn("Failed to schedule termination of {}", c.getName(), e);
                }
            }
        }
        return 1;
    }

    private static void terminate(AbstractCloudComputer<?> computer, AbstractCloudSlave node) {
        try {
            if (computer.getNode() == node) {
                node.terminate();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            LOG.warn("Interrupted while terminating {}", computer.getName(), e);
        } catch (IOException e) {
            LOG.warn("Failed to terminate {}", computer.getName(), e);
        } finally {
            TERMINATING.remove(computer);
        }
    }

    /**
     * Try to connect to it ASAP.
     */
    @Override
    public void start(AbstractCloudComputer c) {
        c.connect(false);
    }

    @Extension
    public static final class DescriptorImpl extends hudson.model.Descriptor<RetentionStrategy<?>> {
        @Override
        public String getDisplayName() {
            return "Docker Cloud Retention Strategy";
        }
    }
}
