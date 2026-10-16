package org.siemac.metamac.srm.web.server.handlers;

import org.siemac.metamac.web.common.shared.exception.MetamacWebException;

import com.arte.statistic.sdmx.v2_1.domain.dto.srm.MaintainableArtefactDto;

/**
 * Outcome of the life cycle transition of a single resource.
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
 *
 * @param <T> concrete type of the resource, so that callers of the individual flow do not need to cast
 */
public class ResourceProcStatusTransitionResult<T extends MaintainableArtefactDto> {

    private final T                   updatedResource;
    private final MetamacWebException streamMessageException;

    public ResourceProcStatusTransitionResult(T updatedResource) {
        this(updatedResource, null);
    }

    public ResourceProcStatusTransitionResult(T updatedResource, MetamacWebException streamMessageException) {
        this.updatedResource = updatedResource;
        this.streamMessageException = streamMessageException;
    }

    public T getUpdatedResource() {
        return updatedResource;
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
