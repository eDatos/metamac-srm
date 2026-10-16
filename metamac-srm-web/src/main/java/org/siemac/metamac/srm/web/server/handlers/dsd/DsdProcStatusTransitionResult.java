package org.siemac.metamac.srm.web.server.handlers.dsd;

import org.siemac.metamac.srm.core.dsd.dto.DataStructureDefinitionMetamacDto;
import org.siemac.metamac.web.common.shared.exception.MetamacWebException;

/**
 * Outcome of the life cycle transition of a single DSD.
 * <p>
 * There are three possible outcomes and the caller tells them apart without catching anything twice:
 * </p>
 * <ul>
 * <li>OK: the transition was applied and {@link #getStreamMessageException()} is <code>null</code>.</li>
 * <li>OK with warnings: the transition was applied but the Kafka messaging failed, so {@link #getStreamMessageException()} carries the reason.</li>
 * <li>KO: the executor throws and no result is built at all.</li>
 * </ul>
 * <p>
 * Notifications are deliberately left out: the caller decides whether to send them one by one or grouped.
 * </p>
 */
public class DsdProcStatusTransitionResult {

    private final DataStructureDefinitionMetamacDto updatedDsd;
    private final MetamacWebException               streamMessageException;

    public DsdProcStatusTransitionResult(DataStructureDefinitionMetamacDto updatedDsd) {
        this(updatedDsd, null);
    }

    public DsdProcStatusTransitionResult(DataStructureDefinitionMetamacDto updatedDsd, MetamacWebException streamMessageException) {
        this.updatedDsd = updatedDsd;
        this.streamMessageException = streamMessageException;
    }

    public DataStructureDefinitionMetamacDto getUpdatedDsd() {
        return updatedDsd;
    }

    /**
     * Reason why the Kafka messaging failed after a successful transition, or <code>null</code> when there was nothing to report.
     */
    public MetamacWebException getStreamMessageException() {
        return streamMessageException;
    }

    public boolean hasStreamMessageException() {
        return streamMessageException != null;
    }
}
