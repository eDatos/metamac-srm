package org.siemac.metamac.srm.web.server.handlers;

import java.util.List;
import java.util.Map;

import org.fornax.cartridges.sculptor.framework.errorhandling.ServiceContext;
import org.siemac.metamac.core.common.enume.domain.TypeExternalArtefactsEnum;
import org.siemac.metamac.core.common.exception.MetamacException;
import org.siemac.metamac.rest.statistical_operations_internal.v1_0.domain.Operation;
import org.siemac.metamac.srm.core.enume.domain.ProcStatusEnum;
import org.siemac.metamac.web.common.shared.exception.MetamacWebException;

import com.arte.statistic.sdmx.v2_1.domain.dto.srm.MaintainableArtefactDto;

/**
 * Everything {@link UpdateResourcesProcStatusBaseActionHandler} needs to run a bulk life cycle operation over one kind of resource.
 * <p>
 * The whole bulk shell — best effort loop, pre-fetch of statistical operations, grouped notifications and error tree — is written once against this interface. DSD is the only implementation today.
 * </p>
 *
 * @param <T> concrete type of the resource
 */
public interface ResourceProcStatusTransitionExecutor<T extends MaintainableArtefactDto> {

    /**
     * Reads the resource again from its URN, right before the transition.
     * <p>
     * The bulk handler never trusts the state carried by the listing: the rejection branch picks a different service method depending on the source state, so a stale state would call the wrong one
     * and produce a confusing error.
     * </p>
     */
    T retrieveResourceByUrn(ServiceContext serviceContext, String urn) throws MetamacException;

    /**
     * Code of the statistical operation the resource belongs to, or <code>null</code> when it has none. Used to resolve every operation once before the loop.
     */
    String getStatisticalOperationCode(T resource);

    /**
     * Kind of resource, needed to build the notifications.
     */
    TypeExternalArtefactsEnum getResourceType();

    /**
     * Applies the transition to a single resource.
     *
     * @param operationsByCode statistical operations already resolved by code, only read when publishing externally
     */
    ResourceProcStatusTransitionResult<T> execute(ServiceContext serviceContext, T resource, ProcStatusEnum nextProcStatus, Boolean forceLatestFinal, Map<String, Operation> operationsByCode)
            throws MetamacException, MetamacWebException;

    /**
     * Sends the publication notice for the resources that went through, when the transition was a publication; does nothing otherwise.
     * <p>
     * Who a publication notice reaches is decided per kind of resource — the DSD narrows it by profile and by statistical operation, the rest do not — so the bulk handler cannot write it once for
     * everyone and asks the executor instead.
     * </p>
     *
     * @param publishedResources resources that completed the transition, never empty
     * @throws MetamacWebException if any notice could not be sent, carrying every failure. Publication already happened, so this is reported as a warning and never undoes anything
     */
    void createPublicationNotification(ServiceContext serviceContext, List<T> publishedResources, ProcStatusEnum nextProcStatus) throws MetamacWebException;
}
