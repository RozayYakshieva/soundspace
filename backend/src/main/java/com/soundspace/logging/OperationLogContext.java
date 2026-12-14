package com.soundspace.logging;

import jakarta.servlet.http.HttpServletRequest;

import java.util.UUID;

public final class OperationLogContext {
    private static final String ATTRIBUTE = OperationLogContext.class.getName();

    final UUID requestId = UUID.randomUUID();
    final String operation;
    UUID userId;
    UUID objectId;

    private OperationLogContext(OperationRoute.Match route) {
        this.operation = route == null ? null : route.operation();
        this.objectId = route == null ? null : route.objectId();
    }

    static OperationLogContext start(HttpServletRequest request) {
        var context = new OperationLogContext(OperationRoute.match(request));
        request.setAttribute(ATTRIBUTE, context);
        return context;
    }

    static OperationLogContext get(HttpServletRequest request) {
        return (OperationLogContext) request.getAttribute(ATTRIBUTE);
    }

    public static void identifyUser(HttpServletRequest request, UUID userId) {
        var context = get(request);
        if (context != null) {
            context.userId = userId;
        }
    }

    public static void identifyObject(HttpServletRequest request, UUID objectId) {
        var context = get(request);
        if (context != null) {
            context.objectId = objectId;
        }
    }
}
