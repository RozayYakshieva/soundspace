package com.soundspace.logging;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.Appender;
import ch.qos.logback.core.AppenderBase;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

class OperationLoggingFilterTest {
    private static final String REQUEST_ID = "request_id";
    private static final String ID = "88888888-0000-4000-8000-000000000001";

    private final OperationLoggingFilter filter = new OperationLoggingFilter();
    private final Logger logger = (Logger) LoggerFactory.getLogger(OperationLoggingFilter.class);
    private final List<ILoggingEvent> events = new CopyOnWriteArrayList<>();
    private final AppenderBase<ILoggingEvent> capture = new AppenderBase<>() {
        @Override
        protected void append(ILoggingEvent event) {
            event.prepareForDeferredProcessing();
            events.add(event);
        }
    };

    @BeforeEach
    void attachAppender() {
        capture.start();
        logger.addAppender(capture);
    }

    @AfterEach
    void detachAppender() {
        logger.detachAppender(capture);
        capture.stop();
    }

    @ParameterizedTest
    @CsvSource({
            "POST, /auth/register, auth.register",
            "POST, /auth/login, auth.login",
            "GET, /auth/session, auth.session",
            "POST, /auth/logout, auth.logout",
            "POST, /tracks, track.upload",
            "GET, /tracks, track.list",
            "PATCH, /tracks/{id}, track.update_metadata",
            "DELETE, /tracks/{id}, track.delete",
            "GET, /tracks/{id}/stream, track.stream",
            "PUT, /tracks/{id}/cover, track.cover.set",
            "GET, /tracks/{id}/cover, track.cover.get",
            "POST, /playlists, playlist.create",
            "GET, /playlists, playlist.list",
            "DELETE, /playlists/{id}, playlist.delete",
            "GET, /playlists/{id}/tracks, playlist.track.list",
            "POST, /playlists/{id}/tracks, playlist.track.add",
            "DELETE, /playlists/{id}/tracks/{id}, playlist.track.remove",
            "PUT, /playlists/{id}/cover, playlist.cover.set",
            "GET, /playlists/{id}/cover, playlist.cover.get",
            "GET, /search, search.tracks",
            "POST, /tracks/{id}/plays, playback.count",
            "HEAD, /tracks/{id}/stream, track.stream"
    })
    void mapsOperationsBeforeSecurityAndMvc(String method, String path, String operation) throws Exception {
        var request = new MockHttpServletRequest(method, "/app/api/v1" + path.replace("{id}", ID));
        request.setContextPath("/app");
        request.addHeader(REQUEST_ID, "untrusted-client-id");
        var response = new MockHttpServletResponse();
        response.setStatus(401);

        filter.doFilter(request, response, (req, res) -> {
            assertThat(UUID.fromString(MDC.get(REQUEST_ID))).isNotNull();
        });

        assertThat(events).singleElement().satisfies(event -> {
            var fields = fields(event);
            assertThat(fields).containsEntry("operation", operation)
                    .containsEntry("outcome", "failure").containsEntry("http_status", 401)
                    .doesNotContainKey("user_id");
            if (path.contains("{id}")) {
                assertThat(fields).containsEntry("object_id", ID);
            } else {
                assertThat(fields).doesNotContainKey("object_id");
            }
            assertThat(event.getMDCPropertyMap().get(REQUEST_ID)).isNotEqualTo("untrusted-client-id");
        });
        assertThat(MDC.get(REQUEST_ID)).isNull();
    }

    @Test
    void correlatesDiagnosticsAndErrorDispatchWithoutRepeatingTheOperation() throws Exception {
        var request = new MockHttpServletRequest("DELETE", "/api/v1/tracks/raw%0Avalue");
        var response = new MockHttpServletResponse();
        var failure = new ServletException("sensitive exception text");

        assertThatThrownBy(() -> filter.doFilter(request, response, (req, res) -> {
            logger.warn("Safe diagnostic");
            throw failure;
        })).isSameAs(failure);
        assertThat(MDC.get(REQUEST_ID)).isNull();

        request.setDispatcherType(DispatcherType.ERROR);
        request.setAttribute(RequestDispatcher.ERROR_REQUEST_URI, request.getRequestURI());
        filter.doFilter(request, response, (req, res) -> logger.warn("Safe error dispatch diagnostic"));

        assertThat(events).hasSize(3);
        assertThat(events).extracting(event -> event.getMDCPropertyMap().get(REQUEST_ID))
                .containsOnly(events.getFirst().getMDCPropertyMap().get(REQUEST_ID));
        assertThat(fields(events.get(1))).containsExactlyInAnyOrderEntriesOf(
                Map.of("operation", "track.delete", "outcome", "failure",
                        "exception_type", ServletException.class.getName()));
        assertThat(events.get(1).getThrowableProxy()).isNull();
        assertThat(MDC.get(REQUEST_ID)).isNull();
    }

    @Test
    void isolatesParallelRequestsAndCleansUpMdcOnEachWorker() throws Exception {
        UUID firstUser = UUID.randomUUID();
        UUID secondUser = UUID.randomUUID();
        UUID firstObject = UUID.randomUUID();
        UUID secondObject = UUID.randomUUID();
        var barrier = new CyclicBarrier(2);
        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(() -> delete(firstUser, firstObject, 204, barrier));
            var second = workers.submit(() -> delete(secondUser, secondObject, 403, barrier));

            String firstRequestId = first.get(10, TimeUnit.SECONDS);
            String secondRequestId = second.get(10, TimeUnit.SECONDS);
            assertThat(firstRequestId).isNotEqualTo(secondRequestId);
            assertThat(events).hasSize(2);
            assertThat(events).extracting(event -> event.getMDCPropertyMap().get(REQUEST_ID))
                    .containsExactlyInAnyOrder(firstRequestId, secondRequestId);
            for (var event : events) {
                String requestId = event.getMDCPropertyMap().get(REQUEST_ID);
                boolean firstRequest = requestId.equals(firstRequestId);
                assertThat(fields(event))
                        .containsEntry("user_id", (firstRequest ? firstUser : secondUser).toString())
                        .containsEntry("object_id", (firstRequest ? firstObject : secondObject).toString())
                        .containsEntry("outcome", firstRequest ? "success" : "failure");
            }
        }
    }

    @Test
    void loggingFailureDoesNotReplaceTheResponseOrTheOriginalException() throws Exception {
        @SuppressWarnings("unchecked")
        Appender<ILoggingEvent> brokenAppender = mock(Appender.class);
        doThrow(new IllegalStateException("Logging failed")).when(brokenAppender).doAppend(any());
        logger.addAppender(brokenAppender);
        try {
            var response = new MockHttpServletResponse();
            response.setStatus(204);
            filter.doFilter(new MockHttpServletRequest("GET", "/api/v1/tracks"), response, (req, res) -> {});
            assertThat(response.getStatus()).isEqualTo(204);
            assertThat(MDC.get(REQUEST_ID)).isNull();

            var failure = new ServletException("Original exception");
            assertThatThrownBy(() -> filter.doFilter(new MockHttpServletRequest("GET", "/api/v1/tracks"),
                    response, (req, res) -> { throw failure; })).isSameAs(failure);
            assertThat(MDC.get(REQUEST_ID)).isNull();
        } finally {
            logger.detachAppender(brokenAppender);
        }
    }

    private String delete(UUID user, UUID object, int status, CyclicBarrier barrier) throws Exception {
        var request = new MockHttpServletRequest("DELETE", "/api/v1/tracks/" + object);
        var response = new MockHttpServletResponse();
        response.setStatus(status);
        var requestId = new AtomicReference<String>();
        filter.doFilter(request, response, (req, res) -> {
            String id = MDC.get(REQUEST_ID);
            requestId.set(id);
            OperationLogContext.identifyUser(request, user);
            try {
                barrier.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new ServletException(exception);
            } catch (BrokenBarrierException | TimeoutException exception) {
                throw new ServletException(exception);
            }
            assertThat(MDC.get(REQUEST_ID)).isEqualTo(id);
        });
        assertThat(MDC.get(REQUEST_ID)).isNull();
        return requestId.get();
    }

    private static Map<String, Object> fields(ILoggingEvent event) {
        return event.getKeyValuePairs().stream().collect(Collectors.toMap(pair -> pair.key, pair -> pair.value));
    }
}
