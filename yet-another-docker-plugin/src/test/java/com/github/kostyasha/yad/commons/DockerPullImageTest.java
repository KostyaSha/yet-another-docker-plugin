package com.github.kostyasha.yad.commons;

import com.github.kostyasha.yad_docker_java.com.github.dockerjava.api.DockerClient;
import com.github.kostyasha.yad_docker_java.com.github.dockerjava.api.command.ListImagesCmd;
import com.github.kostyasha.yad_docker_java.com.github.dockerjava.api.model.Image;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;

import static com.github.kostyasha.yad.commons.DockerImagePullStrategy.PULL_ALWAYS;
import static com.github.kostyasha.yad.commons.DockerImagePullStrategy.PULL_LATEST;
import static com.github.kostyasha.yad.commons.DockerImagePullStrategy.PULL_NEVER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * @author Slawomir Jaranowski
 */
public class DockerPullImageTest {
    static Object[][] data() {
        return new Object[][]{
                {"docker.io/kostyasha/yet-another-docker-plugin:wget-master",
                        "kostyasha/yet-another-docker-plugin:wget-master", PULL_LATEST, false},
                {"kostyasha/yet-another-docker-plugin:wget-master",
                        "kostyasha/yet-another-docker-plugin:wget-master", PULL_LATEST, false},
                {"", "repo/name", PULL_LATEST, true},
                {"repo/name:latest", "repo/name", PULL_LATEST, true},
                {"", "repo/name:latest", PULL_LATEST, true},
                {"repo/name:latest", "repo/name:latest", PULL_LATEST, true},
                {"", "repo/name:1.0", PULL_LATEST, true},
                {"repo/name:1.0", "repo/name:1.0", PULL_LATEST, false},

                {"", "repo/name", PULL_ALWAYS, true},
                {"repo/name:latest", "repo/name", PULL_ALWAYS, true},
                {"", "repo/name:latest", PULL_ALWAYS, true},
                {"repo/name:latest", "repo/name:latest", PULL_ALWAYS, true},
                {"", "repo/name:1.0", PULL_ALWAYS, true},
                {"repo/name:1.0", "repo/name:1.0", PULL_ALWAYS, true},

                {"", "repo/name", PULL_NEVER, false},
                {"repo/name:latest", "repo/name", PULL_NEVER, false},
                {"", "repo/name:latest", PULL_NEVER, false},
                {"repo/name:latest", "repo/name:latest", PULL_NEVER, false},
                {"", "repo/name:1.0", PULL_NEVER, false},
                {"repo/name:1.0", "repo/name:1.0", PULL_NEVER, false}
        };
    }

    @ParameterizedTest(name = "existing image: ''{0}'', image to pull: ''{1}'', strategy: ''{2}''")
    @MethodSource("data")
    public void shouldPullImageTest(String existingImage, String imageName, DockerImagePullStrategy pullStrategy,
                                    boolean shouldPull) {
        DockerPullImage dockerPullImage = new DockerPullImage();
        dockerPullImage.setPullStrategy(pullStrategy);
        DockerClient client = mockDockerClient(mockImage(existingImage));
        assertEquals(shouldPull, dockerPullImage.shouldPullImage(client, imageName));
    }

    private DockerClient mockDockerClient(Image image) {
        ListImagesCmd listImagesCmd = mock(ListImagesCmd.class);
        when(listImagesCmd.exec()).thenReturn(List.of(image));

        DockerClient dockerClient = mock(DockerClient.class);
        when(dockerClient.listImagesCmd()).thenReturn(listImagesCmd);

        return dockerClient;
    }

    private Image mockImage(String repoTag) {
        Image img = mock(Image.class);
        when(img.getRepoTags()).thenReturn(new String[]{repoTag});
        return img;
    }
}
