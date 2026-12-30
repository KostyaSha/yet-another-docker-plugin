package com.github.kostyasha.yad.launcher;

import hudson.slaves.DumbSlave;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;

@WithJenkins
public class DockerComputerJNLPLauncherTest {
    @Test
    public void slaveAgentJnlpIncludesConfiguredTunnel(JenkinsRule jenkins) throws Exception {
        DockerComputerJNLPLauncher launcher = new DockerComputerJNLPLauncher();
        launcher.setTunnel("agents.example.test:31067");

        assertThat(slaveAgentJnlp(jenkins, "with-tunnel", launcher),
                containsString("<argument>-tunnel</argument><argument>agents.example.test:31067</argument>"));
        assertThat(slaveAgentJnlp(jenkins, "without-tunnel", new DockerComputerJNLPLauncher()),
                not(containsString("<argument>-tunnel</argument>")));
    }

    @Test
    public void preparesLauncherWithAgentJarPath() {
        DockerComputerJNLPLauncher launcher = new DockerComputerJNLPLauncher();
        launcher.setAgentJarPath("/opt/jenkins/agent runtime.jar");
        var prepared = (DockerComputerJNLPLauncher) launcher.getPreparedLauncher(null, null, null);
        assertEquals("/opt/jenkins/agent runtime.jar", prepared.getAgentJarPath());
    }

    private String slaveAgentJnlp(JenkinsRule jenkins, String name, DockerComputerJNLPLauncher launcher) throws Exception {
        DockerComputerLauncher prepared = launcher.getPreparedLauncher(null, null, null);
        jenkins.jenkins.addNode(new DumbSlave(name, "/tmp/agent", prepared));

        try (JenkinsRule.WebClient client = jenkins.createWebClient()) {
            return client.goTo("computer/" + name + "/slave-agent.jnlp", "application/x-java-jnlp-file")
                    .getWebResponse().getContentAsString().replaceAll(">\\s+<", "><");
        }
    }
}
