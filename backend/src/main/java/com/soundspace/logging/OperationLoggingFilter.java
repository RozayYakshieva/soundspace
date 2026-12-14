package com.soundspace.logging;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

class OperationLoggingFilter extends OncePerRequestFilter {
    static final String REQUEST_ID = "request_id";
    private static final Logger log = LoggerFactory.getLogger(OperationLoggingFilter.class);

    @Override
    protected boolean shouldNotFilterErrorDispatch() {
        return false;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean initial = request.getDispatcherType() == DispatcherType.REQUEST;
        var context = initial ? OperationLogContext.start(request) : OperationLogContext.get(request);
        if (context == null) {
            chain.doFilter(request, response);
            return;
        }

        String previousId = MDC.get(REQUEST_ID);
        MDC.put(REQUEST_ID, context.requestId.toString());
        Throwable failure = null;
        try {
            chain.doFilter(request, response);
        } catch (IOException | ServletException | RuntimeException | Error exception) {
            failure = exception;
            throw exception;
        } finally {
            try {
                if (initial && context.operation != null) {
                    logResult(context, response, failure);
                }
            } finally {
                if (previousId == null) {
                    MDC.remove(REQUEST_ID);
                } else {
                    MDC.put(REQUEST_ID, previousId);
                }
            }
        }
    }

    private void logResult(OperationLogContext context, HttpServletResponse response, Throwable failure) {
        try {
            int status = response.getStatus();
            boolean success = failure == null && status >= 200 && status < 300;
            var event = log.atInfo()
                    .addKeyValue("operation", context.operation)
                    .addKeyValue("outcome", success ? "success" : "failure");
            if (failure == null || response.isCommitted()) {
                event.addKeyValue("http_status", status);
            }
            if (failure != null) {
                var cause = failure instanceof ServletException servletException && servletException.getCause() != null
                        ? servletException.getCause() : failure;
                event.addKeyValue("exception_type", cause.getClass().getName());
            }
            if (context.userId != null) {
                event.addKeyValue("user_id", context.userId.toString());
            }
            if (context.objectId != null) {
                event.addKeyValue("object_id", context.objectId.toString());
            }
            event.log("Operation completed");
        } catch (RuntimeException ignored) {
            // A logging failure must never replace the response or the original exception.
        }
    }
}
