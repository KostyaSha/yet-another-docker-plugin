package com.github.kostyasha.yad.utils;

import com.github.kostyasha.yad.DockerCloud;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * @author Sam Gleske (@samrocketman on GitHub)
 */
public class DockerCloudLoadComparatorTest {

    @Test
    public void testDockerCloudLoadComparison() throws Exception {
        DockerCloud mockCloudNoLoad = mock(DockerCloud.class);
        DockerCloud mockCloudLoad = mock(DockerCloud.class);
        //cloud with no load
        when(mockCloudNoLoad.countCurrentDockerSlaves(null)).thenReturn(0);
        //cloud with load
        when(mockCloudLoad.countCurrentDockerSlaves(null)).thenReturn(1);

        List<DockerCloud> unsortedClouds = Arrays.asList(mockCloudLoad, mockCloudNoLoad);
        List<DockerCloud> sortedClouds = Arrays.asList(mockCloudNoLoad, mockCloudLoad);

        //test sorting clouds using the DockerCloudLoadComparator
        unsortedClouds.sort(new DockerCloudLoadComparator());

        //unsortedClouds should now be sorted
        assertThat(sortedClouds, is(unsortedClouds));
    }
}
