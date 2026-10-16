package org.siemac.metamac.srm.web.server.handlers;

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
}
