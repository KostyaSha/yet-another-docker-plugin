package com.github.kostyasha.yad.utils;

import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.Date;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

import static com.github.kostyasha.yad.utils.HostAndPortChecker.create;
import static java.lang.System.currentTimeMillis;
import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.both;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.lessThan;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * @author lanwen (Merkushev Kirill)
 */
public class PortUtilsTest {

    public static final int RETRY_COUNT = 2;
    public static final int DELAY = (int) SECONDS.toMillis(6);
    public static final int RETRY_DELAY = (int) SECONDS.toMillis(1);

    @AutoClose
    private ServerSocket server;
    private HostAndPortChecker checker;

    @BeforeEach
    void startServer() throws IOException {
        server = new ServerSocket(0);
        server.setReuseAddress(true);
        checker = create(server.getInetAddress().getHostAddress(), server.getLocalPort());
    }

    @Test
    public void shouldConnectToServerSuccessfully() throws Exception {
        assertThat("Server is up and should connect", checker.openSocket(), is(true));
    }

    @Test
    public void shouldNotConnectToUnusedPort() throws Exception {
        assertThat("Unused port should not be connectible", create("localhost", 0).openSocket(), is(false));
    }

    @Test
    public void shouldWaitForPortAvailableUntilTimeout() throws Exception {
        long before = currentTimeMillis();
        assertThat("Unused port should not be connectible",
                create("localhost", 0).withRetries(RETRY_COUNT)
                        .withEveryRetryWaitFor(DELAY, MILLISECONDS), is(false));
        assertThat("Should wait for timeout", new Date(currentTimeMillis()),
                greaterThanOrEqualTo(new Date(before + RETRY_COUNT * DELAY)));
    }

    @Test
    public void shouldThrowIllegalStateExOnNotAvailPort() throws Exception {
        assertThrows(IllegalStateException.class, () ->
                create("localhost", 0).withRetries(RETRY_COUNT).bySshWithEveryRetryWaitFor(DELAY, MILLISECONDS));
    }

    @Test
    public void shouldWaitIfPortAvailableButNotSshUntilTimeoutAndThrowEx() throws Exception {
        long before = currentTimeMillis();
        assertThrows(IOException.class, () ->
                checker.withRetries(RETRY_COUNT)
                        .bySshWithEveryRetryWaitFor(RETRY_DELAY, MILLISECONDS));
        assertThat("Should wait for timeout", new Date(currentTimeMillis()),
                greaterThanOrEqualTo(new Date(before + RETRY_COUNT * RETRY_DELAY)));
    }

    @Test
    public void shouldReturnWithoutWaitIfPortAvailable() throws Exception {
        long before = currentTimeMillis();
        assertThat("Used port should be connectible",
                checker.withEveryRetryWaitFor(RETRY_DELAY, MILLISECONDS), is(true));
        assertThat("Should not wait", new Date(currentTimeMillis()), lessThan(new Date(before + DELAY)));
    }

    @Test
    public void shouldRetryIfPortIsNotAvailableNow() throws Exception {
        int retries = RETRY_COUNT * 2;

        int port = server.getLocalPort();
        server.close();
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();
        long before = currentTimeMillis();
        try {
            var rebound = executor.schedule(() -> new ServerSocket(port), 2 * DELAY, MILLISECONDS);
            boolean connected = checker.withRetries(retries).withEveryRetryWaitFor(DELAY, MILLISECONDS);
            server = rebound.get(1, SECONDS);
            assertThat("Used port should be connectible", connected, is(true));
        } finally {
            executor.shutdownNow();
        }

        assertThat("Should wait then retry", new Date(currentTimeMillis()),
                both(greaterThanOrEqualTo(new Date(before + 2 * DELAY)))
                        .and(lessThan(new Date(before + retries * DELAY))));
    }
}
