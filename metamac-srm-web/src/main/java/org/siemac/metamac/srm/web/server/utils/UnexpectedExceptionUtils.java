package org.siemac.metamac.srm.web.server.utils;

import org.siemac.metamac.web.common.shared.exception.MetamacWebException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class UnexpectedExceptionUtils {

    private static final Logger LOG = LoggerFactory.getLogger(UnexpectedExceptionUtils.class);

    private UnexpectedExceptionUtils() {
        // nothing to do
    }

    /**
     * Logs a RuntimeException that no caller anticipated (a bug, an infrastructure hiccup) at full severity, so it does not go unnoticed by being silently downgraded to an ordinary business
     * failure, and wraps it into the generic, already translated exception the caller wants to report to the user.
     */
    public static MetamacWebException logAndWrap(String logMessage, RuntimeException thrownException, String exceptionCode, String translatedMessage) {
        LOG.error(logMessage, thrownException);
        return new MetamacWebException(exceptionCode, translatedMessage);
    }

}
