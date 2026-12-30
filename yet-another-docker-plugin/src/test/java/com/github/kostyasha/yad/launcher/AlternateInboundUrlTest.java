package com.github.kostyasha.yad.launcher;

import hudson.Functions;
import hudson.TcpSlaveAgentListener;
import hudson.model.Slave;
import hudson.slaves.DumbSlave;
import hudson.slaves.JNLPLauncher;
import hudson.slaves.SlaveComputer;
import jenkins.model.JenkinsLocationConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@WithJenkins
public class AlternateInboundUrlTest {
    @TempDir
    Path temp;

    @Test
    @DisabledOnOs(OS.WINDOWS)
    public void shellAgentConnectsThroughAlternateUrlAndTunnel(JenkinsRule j) throws Exception {
        connectAgent(j, false, true, false);
    }

    @Test
    @EnabledIf(value = "hasPowerShell", disabledReason = "PowerShell is required")
    public void powerShellAgentConnectsThroughAlternateUrlAndTunnel(JenkinsRule j) throws Exception {
        connectAgent(j, true, true, false);
    }

    @Test
    @DisabledOnOs(OS.WINDOWS)
    public void shellAgentUsesLocalJarWithAlternateUrl(JenkinsRule j) throws Exception {
        connectAgent(j, false, true, true);
    }

    @Test
    @DisabledOnOs(OS.WINDOWS)
    public void shellAgentUsesLocalJarWithDefaultUrl(JenkinsRule j) throws Exception {
        connectAgent(j, false, false, true);
    }

    @Test
    @EnabledIf(value = "hasPowerShell", disabledReason = "PowerShell is required")
    public void powerShellAgentUsesLocalJar(JenkinsRule j) throws Exception {
        connectAgent(j, true, true, true);
    }

    static boolean hasPowerShell() {
        return Functions.isWindows() || Arrays.stream(System.getenv("PATH").split(File.pathSeparator))
                .anyMatch(dir -> Files.isExecutable(Path.of(dir, "pwsh")));
    }

    private void connectAgent(JenkinsRule j, boolean powerShell, boolean alternateUrl, boolean localJar) throws Exception {
        String reachable = j.getURL().toExternalForm();
        JenkinsLocationConfiguration.get().setUrl(alternateUrl ? "http://127.0.0.1:0/unreachable/" : reachable);
        j.jenkins.setSlaveAgentPort(0);
        DockerComputerJNLPLauncher docker = new DockerComputerJNLPLauncher();
        docker.setJenkinsUrl(alternateUrl ? reachable : "");
        docker.setTunnel("127.0.0.1:" + j.jenkins.getTcpSlaveAgentListener().getPort());
        JNLPLauncher inbound = docker.getLauncher();

        Path root = Files.createDirectory(temp.resolve("agent with spaces"));
        if (localJar) {
            Path jar = root.resolve("preinstalled agent's $runtime.jar");
            Files.write(jar, new Slave.JnlpJar("slave.jar").readFully());
            docker.setAgentJarPath(jar.toString());
        }
        DumbSlave agent = new DumbSlave("inbound agent", root.toString(), inbound);
        j.jenkins.addNode(agent);
        SlaveComputer computer = (SlaveComputer) agent.toComputer();
        assertNotNull(computer);
        String rootUrl = docker.getJenkinsUrl(j.jenkins.getRootUrl());
        assertEquals("", InboundAgentArguments.forLaunch("", rootUrl, "", computer, inbound));

        Map<String, String> config = new LinkedHashMap<>();
        config.put("JENKINS_URL", rootUrl);
        config.put("INBOUND_ARGS_B64", InboundAgentArguments.forLaunch(docker.getJenkinsUrl(), rootUrl,
                docker.getAgentJarPath(), computer, inbound));
        config.put("USE_LOCAL_AGENT_JAR", Boolean.toString(localJar));
        config.put("COMPUTER_URL", computer.getUrl());
        config.put("COMPUTER_SECRET", computer.getJnlpMac());
        config.put("JENKINS_HOME", root.toString());
        config.put("JENKINS_USER", System.getProperty("user.name"));
        config.put("JAVA_OPTS", "");
        config.put("SLAVE_OPTS", "");
        config.put("NO_RECONNECT_SLAVE", "true");
        config.put("NO_CERTIFICATE_CHECK", "false");

        // Discovery advertises an unusable TCP port. Only the configured tunnel can connect.
        Integer originalPort = TcpSlaveAgentListener.CLI_PORT;
        TcpSlaveAgentListener.CLI_PORT = 1;
        try {
            Process process = startBootstrap(config, powerShell);
            try {
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
                while (computer.isOffline() && process.isAlive() && System.nanoTime() < deadline) {
                    Thread.sleep(100);
                }
                assertTrue(computer.isOnline(), "Remoting did not connect through the configured URL and tunnel");
                assertTrue(Files.isDirectory(root.resolve("remoting")), "Remoting did not use the agent work directory");
                if (localJar) {
                    assertFalse(Files.exists(root.resolve("slave.jar")), "The bootstrap downloaded slave.jar");
                } else {
                    assertTrue(Files.isRegularFile(root.resolve("slave.jar")), "The bootstrap did not download slave.jar");
                }
            } finally {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly().waitFor(10, TimeUnit.SECONDS);
            }
        } finally {
            TcpSlaveAgentListener.CLI_PORT = originalPort;
        }
    }

    private Process startBootstrap(Map<String, String> values, boolean powerShell) throws Exception {
        String extension = powerShell ? ".ps1" : ".sh";
        Path script = temp.resolve("init" + extension);
        try (InputStream resource = DockerComputerJNLPLauncher.class.getResourceAsStream("DockerComputerJNLPLauncher/init" + extension)) {
            assertNotNull(resource);
            Files.copy(resource, script);
        }
        StringBuilder config = new StringBuilder();
        values.forEach((key, value) -> {
            if (powerShell) {
                config.append('$');
            }
            config.append(key).append("='").append(value.replace("'", powerShell ? "''" : "'\\''")).append("'\n");
        });
        Files.writeString(script.resolveSibling("config" + extension), config);
        ProcessBuilder builder = powerShell
                ? new ProcessBuilder(Functions.isWindows() ? "powershell.exe" : "pwsh", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File", script.toString(), "10")
                : new ProcessBuilder("sh", script.toString(), "10");
        return builder.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
    }
}
