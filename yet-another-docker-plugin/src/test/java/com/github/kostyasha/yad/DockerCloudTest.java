package com.github.kostyasha.yad;

import com.cloudbees.plugins.credentials.CredentialsScope;
import com.cloudbees.plugins.credentials.SystemCredentialsProvider;
import com.github.kostyasha.yad.commons.DockerContainerRestartPolicy;
import com.github.kostyasha.yad.commons.DockerCreateContainer;
import hudson.util.Secret;
import hudson.util.XStream2;
import com.github.kostyasha.yad.commons.DockerImagePullStrategy;
import com.github.kostyasha.yad.commons.DockerPullImage;
import com.github.kostyasha.yad.commons.DockerRemoveContainer;
import com.github.kostyasha.yad.commons.DockerStopContainer;
import com.github.kostyasha.yad.launcher.DockerComputerJNLPLauncher;
import com.github.kostyasha.yad.strategy.DockerOnceRetentionStrategy;
import hudson.model.Node;
import hudson.slaves.EnvironmentVariablesNodeProperty;
import org.hamcrest.Matcher;
import org.htmlunit.html.HtmlCheckBoxInput;
import org.jenkinsci.plugins.docker.commons.credentials.DockerServerCredentials;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

import java.util.ArrayList;

import static com.github.kostyasha.yad.commons.DockerContainerRestartPolicyName.NO;
import static java.util.Collections.singletonList;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.core.Is.is;

/**
 * Ensure that the cloud configuration survives a round trip through the configuration page.
 *
 * @author Kanstantsin Shautsou
 */
@WithJenkins
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class DockerCloudTest {
    // JenkinsExtension only tears down rules injected at method scope.
    @AutoClose("after")
    private JenkinsRule j;
    private PreparedCloud clouds;

    @BeforeAll
    void setUp(JenkinsRule j) throws Exception {
        this.j = j;
        clouds = new PreparedCloud(j);
    }

    private static class PreparedCloud {
        final DockerCloud before;
        final DockerCloud after;

        public DockerSlaveTemplate getTemplateAfter() {
            return after.getTemplates().get(0);
        }

        public DockerContainerLifecycle getLifecycleAfter() {
            return getTemplateAfter().getDockerContainerLifecycle();
        }

        public DockerSlaveTemplate getTemplateBefore() {
            return before.getTemplates().get(0);
        }

        public DockerContainerLifecycle getLifecycleBefore() {
            return getTemplateBefore().getDockerContainerLifecycle();
        }

        PreparedCloud(JenkinsRule j) throws Exception {
            final DockerServerCredentials dockerServerCredentials = new DockerServerCredentials(
                    CredentialsScope.GLOBAL, // scope
                    null, // id
                    "description", //desc
                    Secret.fromString("keypem"),
                    "certpem",
                    "capem"
            );
            SystemCredentialsProvider.getInstance().getCredentials().add(dockerServerCredentials);

            final EnvironmentVariablesNodeProperty.Entry entry = new EnvironmentVariablesNodeProperty.Entry("kee", "vasdfs");
            final EnvironmentVariablesNodeProperty variablesNodeProperty = new EnvironmentVariablesNodeProperty(singletonList(entry));

            final DockerConnector connector = new DockerConnector("http://sdfs.com:234");
            connector.setCredentialsId(dockerServerCredentials.getId());
            connector.setConnectTimeout(1001);
            connector.setReadTimeout(1002);

            final DockerPullImage pullImage = new DockerPullImage();
            pullImage.setPullStrategy(DockerImagePullStrategy.PULL_ALWAYS);

            final DockerComputerJNLPLauncher launcher = new DockerComputerJNLPLauncher();
            launcher.setLaunchTimeout(100);
            launcher.setUser("jenkins");
            launcher.setJenkinsUrl("http://jenkins");
            launcher.setJvmOpts("-blah");
            launcher.setSlaveOpts("-more");
            launcher.setNoCertificateCheck(true);
            launcher.setNoReconnect(false);

            final DockerCreateContainer createContainer = new DockerCreateContainer();
            createContainer.setBindAllPorts(true);
            createContainer.setBindPorts("234");
            createContainer.setCommand("sdfff");
            createContainer.setCpuShares(3);
            createContainer.setCpus("0.25");
            createContainer.setNetworkMode("bridge");
            createContainer.setConnectNetworks("special_net\nbackend");
            createContainer.setDnsHosts(singletonList("dsf"));
            createContainer.setEnvironment(singletonList("sdf"));
            createContainer.setExtraHosts(singletonList("hoststs"));
            createContainer.setHostname("hostname.local");
            createContainer.setMacAddress("33:44:33:66:66:33");
            createContainer.setMemoryLimit(33333333L);
            createContainer.setCapAdd("CAP_SYS_PTRACE\nNET_ADMIN");
            createContainer.setPrivileged(false);
            createContainer.setTty(false);
            createContainer.setVolumes(singletonList("ssdf:/sdfsdf/sdf"));
            createContainer.setVolumesFrom(singletonList("sdfsd:/sdfsdf"));
            createContainer.setDevices(singletonList("/dev/sdc:/dev/sdc:rw"));
            createContainer.setCpusetCpus("1");
            createContainer.setCpusetMems("2");
            createContainer.setLinksString("some");
            createContainer.setShmSize(102L);
            createContainer.setRestartPolicy(new DockerContainerRestartPolicy(NO, 0));
            createContainer.setWorkdir("workdir");
            createContainer.setUser("user");
            createContainer.setDockerLabels(singletonList("testlabel=testvalue"));

            final DockerStopContainer stopContainer = new DockerStopContainer();
            stopContainer.setTimeout(100);

            final DockerRemoveContainer removeContainer = new DockerRemoveContainer();
            removeContainer.setForce(true);
            removeContainer.setRemoveVolumes(true);


            final DockerContainerLifecycle containerLifecycle = new DockerContainerLifecycle();
            containerLifecycle.setImage("sdf/sdf:df");
            containerLifecycle.setPullImage(pullImage);
            containerLifecycle.setCreateContainer(createContainer);
            containerLifecycle.setStopContainer(stopContainer);
            containerLifecycle.setRemoveContainer(removeContainer);

            final DockerSlaveTemplate dockerSlaveTemplate = new DockerSlaveTemplate();
            dockerSlaveTemplate.setDockerContainerLifecycle(containerLifecycle);
            dockerSlaveTemplate.setLabelString("some-label");
            dockerSlaveTemplate.setLauncher(launcher);
            dockerSlaveTemplate.setMaxCapacity(233);
            dockerSlaveTemplate.setMode(Node.Mode.EXCLUSIVE);
            dockerSlaveTemplate.setNodeProperties(singletonList(variablesNodeProperty));
            dockerSlaveTemplate.setRemoteFs("/remotefs");
            dockerSlaveTemplate.setRemoteFsMapping("/mnt/agent");
            dockerSlaveTemplate.setNumExecutors(1); // need to be verified with other retention strategy
            dockerSlaveTemplate.setRetentionStrategy(new DockerOnceRetentionStrategy(30));

            final ArrayList<DockerSlaveTemplate> dockerSlaveTemplates = new ArrayList<>();
            dockerSlaveTemplates.add(dockerSlaveTemplate);
            before = new DockerCloud("docker-cloud", dockerSlaveTemplates, 17, connector);

            j.jenkins.clouds.add(before);
            j.jenkins.save();

            j.configRoundtrip();

            after = (DockerCloud) j.jenkins.getCloud("docker-cloud");
        }
    }

    @Test
    public void dockerCloud() {
        assertThat(clouds.getTemplateAfter().getRemoteFsMapping(), is("/mnt/agent"));
        XStream2 xml = new XStream2();
        DockerSlaveTemplate restored = (DockerSlaveTemplate) xml.fromXML(xml.toXML(clouds.getTemplateAfter()));
        assertThat(restored.getRemoteFsMapping(), is("/mnt/agent"));
        assertThatConfig(clouds.after,
                equalTo(clouds.before));

        assertThatConfig(clouds.after.getTemplates().size(),
                is(clouds.before.getTemplates().size()));
    }

    @Test
    public void dockerConnector() {
        assertThatConfig(clouds.after.getConnector(),
                equalTo(clouds.before.getConnector()));
    }

    @Test
    public void template() {
        assertThatConfig(clouds.getTemplateAfter(),
                equalTo(clouds.getTemplateBefore()));
    }

    @Test
    public void containerLifecycle() {
        final DockerContainerLifecycle lifecycleBefore = clouds.getTemplateBefore().getDockerContainerLifecycle();
        final DockerContainerLifecycle lifecycleAfter = clouds.getTemplateAfter().getDockerContainerLifecycle();

        assertThatConfig(lifecycleAfter,
                equalTo(lifecycleBefore));
    }

    @Test
    public void pullImage() {
        assertThatConfig(clouds.getLifecycleAfter().getPullImage(),
                equalTo(clouds.getLifecycleBefore().getPullImage()));
    }

    @Test
    public void createContainer() {
        assertThatConfig(clouds.getLifecycleAfter().getCreateContainer(),
                equalTo(clouds.getLifecycleBefore().getCreateContainer()));
    }

    @Test
    public void persistsGmsaCredentialSpec() throws Exception {
        try (JenkinsRule.WebClient client = j.createWebClient()) {
            var form = client.goTo(clouds.after.getUrl() + "configure").getFormByName("config");
            form.getTextAreaByName("_.securityOptsString").setText("credentialspec=file://domain_gmsa-group.json");
            j.submit(form);
        }
        DockerCloud saved = (DockerCloud) j.jenkins.getCloud(clouds.after.name);
        XStream2 xml = new XStream2();
        DockerCloud restored = (DockerCloud) xml.fromXML(xml.toXML(saved));
        assertThat(restored.getTemplates().get(0).getDockerContainerLifecycle()
                .getCreateContainer().getSecurityOptsString(), is("credentialspec=file://domain_gmsa-group.json"));
    }

    @Test
    public void persistsStorageOptions() throws Exception {
        try (JenkinsRule.WebClient client = j.createWebClient()) {
            var form = client.goTo(clouds.after.getUrl() + "configure").getFormByName("config");
            form.getTextAreaByName("_.storageOptsString").setText("size=50GB");
            j.submit(form);
        }
        DockerCloud saved = (DockerCloud) j.jenkins.getCloud(clouds.after.name);
        XStream2 xml = new XStream2();
        DockerCloud restored = (DockerCloud) xml.fromXML(xml.toXML(saved));
        assertThat(restored.getTemplates().get(0).getDockerContainerLifecycle()
                .getCreateContainer().getStorageOptsString(), is("size=50GB"));
    }

    @Test
    public void persistsTmpfsMounts() throws Exception {
        try (JenkinsRule.WebClient client = j.createWebClient()) {
            var form = client.goTo(clouds.after.getUrl() + "configure").getFormByName("config");
            form.getTextAreaByName("_.tmpfsMounts").setText("/run");
            j.submit(form);
        }
        DockerCloud saved = (DockerCloud) j.jenkins.getCloud(clouds.after.name);
        XStream2 xml = new XStream2();
        DockerCloud restored = (DockerCloud) xml.fromXML(xml.toXML(saved));
        assertThat(restored.getTemplates().get(0).getDockerContainerLifecycle()
                .getCreateContainer().getTmpfsMounts(), is("/run"));
    }

    @Test
    public void persistsSupplementaryGroups() throws Exception {
        try (JenkinsRule.WebClient client = j.createWebClient()) {
            var form = client.goTo(clouds.after.getUrl() + "configure").getFormByName("config");
            form.getTextAreaByName("_.supplementaryGroupsString").setText("997\nvideo");
            j.submit(form);
        }
        DockerCloud saved = (DockerCloud) j.jenkins.getCloud(clouds.after.name);
        XStream2 xml = new XStream2();
        DockerCloud restored = (DockerCloud) xml.fromXML(xml.toXML(saved));
        assertThat(restored.getTemplates().get(0).getDockerContainerLifecycle()
                .getCreateContainer().getSupplementaryGroupsString(), is("997\nvideo"));
    }

    @Test
    public void persistsImageBasedAgentNaming() throws Exception {
        try (JenkinsRule.WebClient client = j.createWebClient()) {
            var form = client.goTo(clouds.after.getUrl() + "configure").getFormByName("config");
            HtmlCheckBoxInput checkbox = form.getInputByName("_.includeImageInAgentName");
            checkbox.setChecked(true);
            j.submit(form);
        }
        DockerCloud saved = (DockerCloud) j.jenkins.getCloud(clouds.after.name);
        XStream2 xml = new XStream2();
        DockerCloud restored = (DockerCloud) xml.fromXML(xml.toXML(saved));
        assertThat(restored.getTemplates().get(0).isIncludeImageInAgentName(), is(true));
    }

    @Test
    public void stopContainer() {
        assertThatConfig(clouds.getLifecycleAfter().getStopContainer(),
                equalTo(clouds.getLifecycleBefore().getStopContainer()));
    }

    @Test
    public void removeContainer() {
        assertThatConfig(clouds.getLifecycleAfter().getRemoveContainer(),
                equalTo(clouds.getLifecycleBefore().getRemoveContainer()));
    }

    public static <T> void assertThatConfig(T actual, Matcher<? super T> matcher) {
        assertThat("Page configuration must match before and after page save", actual, matcher);
    }
}
