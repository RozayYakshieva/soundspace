package com.soundspace.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.turbo.TurboFilter;
import ch.qos.logback.core.spi.FilterReply;
import org.slf4j.Marker;

public final class SafeDiagnosticFilter extends TurboFilter {
    private static final String MVC = "org.springframework.web.servlet.mvc.support.DefaultHandlerExceptionResolver";
    private static final String JDBC = "org.hibernate.orm.jdbc.error";
    private static final String AUDIO = "org.jaudiotagger";

    @Override
    public FilterReply decide(Marker marker, Logger logger, Level level, String message, Object[] arguments,
                              Throwable exception) {
        String source = logger.getName();
        if (!source.equals(MVC) && !source.equals(JDBC) && !source.startsWith(JDBC + ".")
                && !source.equals(AUDIO) && !source.startsWith(AUDIO + ".")) {
            return FilterReply.NEUTRAL;
        }
        // Logback also calls this filter to check whether a level is enabled before creating an event.
        if (message == null && arguments == null && exception == null) {
            return FilterReply.NEUTRAL;
        }
        if (level.isGreaterOrEqual(logger.getEffectiveLevel())) {
            try {
                var event = logger.getLoggerContext().getLogger(SafeDiagnosticFilter.class.getName())
                        .atLevel(org.slf4j.event.Level.valueOf(level.toString()))
                        .addKeyValue("source_logger", source);
                if (exception != null) {
                    event.addKeyValue("exception_type", exception.getClass().getName());
                }
                event.log("Server diagnostic");
            } catch (RuntimeException ignored) {
                // Deny the original record even if writing the safe diagnostic fails.
            }
        }
        return FilterReply.DENY;
    }
}
