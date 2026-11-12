package org.siemac.metamac.srm.web.server.handlers;

import java.util.ArrayList;
import java.util.List;

import org.siemac.metamac.web.common.shared.exception.MetamacWebException;

/**
 * What happened with a whole bulk request over a set of resources: which ones made it, the tree of failures and the tree of warnings about the ones that made it.
 * <p>
 * Nothing here is tied to the life cycle: it is the shape of any best effort bulk operation whose resources are identified by URN, which is why it does not live inside the handler that first needed
 * it.
 * </p>
 */
public class BulkOperationOutcome {

    private final List<String>  updatedUrns = new ArrayList<String>();
    private MetamacWebException failuresException;
    private MetamacWebException notificationException;

    public List<String> getUpdatedUrns() {
        return updatedUrns;
    }

    public MetamacWebException getFailuresException() {
        return failuresException;
    }

    public void setFailuresException(MetamacWebException failuresException) {
        this.failuresException = failuresException;
    }

    public MetamacWebException getNotificationException() {
        return notificationException;
    }

    public void setNotificationException(MetamacWebException notificationException) {
        this.notificationException = notificationException;
    }
}
