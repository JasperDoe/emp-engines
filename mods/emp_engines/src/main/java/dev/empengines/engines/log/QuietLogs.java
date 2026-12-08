package dev.empengines.engines.log;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.core.Filter;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.LoggerConfig;
import org.apache.logging.log4j.core.filter.AbstractFilter;

/**
 * Keeps the console and logs readable for players: other mods' warnings are dropped, the pack's own messages and every
 * error still come through, and the pack announces itself with its version. Installed as early as a mod can run (by
 * {@link QuietLogsMixinPlugin}, while mixins load); the few warnings printed before that (mod discovery) stay.
 * Start the game with {@code -Demp.logs.verbose=true} to see everything again.
 */
public final class QuietLogs {
    /** The pack's version, printed at start-up. Bump with each release. */
    public static final String PACK_VERSION = "0.2";
    private static final Logger LOGGER = LogManager.getLogger("Empyrean Engines");
    private static boolean installed;

    static synchronized void install() {
        if (installed) return;
        installed = true;
        LOGGER.info("Create: Empyrean Engines v{}", PACK_VERSION);
        if (Boolean.getBoolean("emp.logs.verbose")) return;
        try {
            LoggerContext ctx = (LoggerContext) LogManager.getContext(false);
            Configuration config = ctx.getConfiguration();
            Filter filter = new OthersWarnings();
            filter.start();
            config.getRootLogger().addFilter(filter);
            for (LoggerConfig lc : config.getLoggers().values()) lc.addFilter(filter);
            ctx.updateLoggers();
        } catch (Throwable t) {
            LOGGER.debug("Couldn't quieten the logs: {}", t.toString());
        }
    }

    /** Drops WARN from anything that isn't the pack's own code. */
    private static final class OthersWarnings extends AbstractFilter {
        OthersWarnings() { super(Result.NEUTRAL, Result.NEUTRAL); }

        @Override
        public Result filter(LogEvent event) {
            if (event.getLevel() != Level.WARN) return Result.NEUTRAL;
            String name = event.getLoggerName();
            if (name != null && (name.startsWith("dev.empengines") || name.equals("Empyrean Engines"))) return Result.NEUTRAL;
            return Result.DENY;
        }
    }

    private QuietLogs() {}
}
