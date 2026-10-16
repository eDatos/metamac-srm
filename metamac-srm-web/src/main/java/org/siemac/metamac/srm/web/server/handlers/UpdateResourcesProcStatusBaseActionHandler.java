package org.siemac.metamac.srm.web.server.handlers;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.fornax.cartridges.sculptor.framework.errorhandling.ServiceContext;
import org.siemac.metamac.core.common.exception.MetamacException;
import org.siemac.metamac.core.common.exception.MetamacExceptionItem;
import org.siemac.metamac.core.common.util.ServiceContextUtils;
import org.siemac.metamac.rest.statistical_operations_internal.v1_0.domain.Operation;
import org.siemac.metamac.srm.core.enume.domain.ProcStatusEnum;
import org.siemac.metamac.srm.web.server.rest.NoticesRestInternalFacade;
import org.siemac.metamac.srm.web.server.rest.StatisticalOperationsRestInternalFacade;
import org.siemac.metamac.srm.web.shared.WebMessageExceptionsConstants;
import org.siemac.metamac.web.common.server.ServiceContextHolder;
import org.siemac.metamac.web.common.server.handlers.SecurityActionHandler;
import org.siemac.metamac.web.common.server.utils.WebExceptionUtils;
import org.siemac.metamac.web.common.server.utils.WebTranslateExceptions;
import org.siemac.metamac.web.common.shared.exception.MetamacWebException;
import org.siemac.metamac.web.common.shared.exception.MetamacWebExceptionItem;
import org.springframework.beans.factory.annotation.Autowired;

import com.arte.statistic.sdmx.v2_1.domain.dto.srm.MaintainableArtefactDto;
import com.gwtplatform.dispatch.shared.Action;
import com.gwtplatform.dispatch.shared.Result;

/**
 * Bulk life cycle transition over a set of resources, written once for every kind of resource.
 * <p>
 * Subclasses only provide the executor and build their own result; the loop, the pre-fetch of statistical operations, the grouped notifications and the error tree live here.
 * </p>
 * <p>
 * <b>Best effort</b>: the loop never stops at the first failure. Each iteration of the service facade opens its own transaction — the GWTP handler is not transactional — so partial success is
 * committed. Wrapping this handler in a transaction would mark everything rollback-only on the first failure and throw the successes away.
 * </p>
 *
 * @param <A> action type
 * @param <R> result type
 * @param <T> concrete type of the resource
 */
public abstract class UpdateResourcesProcStatusBaseActionHandler<A extends Action<R>, R extends Result, T extends MaintainableArtefactDto> extends SecurityActionHandler<A, R> {

    @Autowired
    private WebTranslateExceptions                  webTranslateExceptions;

    @Autowired
    private NoticesRestInternalFacade               noticesRestInternalFacade;

    @Autowired
    private StatisticalOperationsRestInternalFacade statisticalOperationsRestInternalFacade;

    public UpdateResourcesProcStatusBaseActionHandler(Class<A> actionType) {
        super(actionType);
    }

    protected abstract ResourceProcStatusTransitionExecutor<T> getExecutor();

    /**
     * Runs the transition over every URN and reports what happened with each one.
     */
    protected BulkProcStatusTransitionOutcome executeTransitions(List<String> urns, ProcStatusEnum nextProcStatus, Boolean forceLatestFinal) {

        ServiceContext serviceContext = ServiceContextHolder.getCurrentServiceContext();
        ResourceProcStatusTransitionExecutor<T> executor = getExecutor();

        BulkProcStatusTransitionOutcome outcome = new BulkProcStatusTransitionOutcome();
        MetamacException failures = new MetamacException(new ArrayList<MetamacExceptionItem>());
        MetamacException warnings = new MetamacException(new ArrayList<MetamacExceptionItem>());

        if (urns == null) {
            return outcome;
        }

        // Pass 1: read every resource again, so that the transition is decided on the real state and not on a listing that may have gone stale
        List<T> resources = new ArrayList<T>();
        for (String urn : urns) {
            try {
                resources.add(executor.retrieveResourceByUrn(serviceContext, urn));
            } catch (MetamacException e) {
                addFailure(failures, nextProcStatus, urn, e);
            }
        }

        Map<String, Operation> operationsByCode = retrieveOperationsByCode(serviceContext, executor, resources, nextProcStatus, failures);

        // Pass 2: apply the transition, never stopping at the first failure
        List<MaintainableArtefactDto> updatedResources = new ArrayList<MaintainableArtefactDto>();
        List<MaintainableArtefactDto> resourcesWithStreamMessageError = new ArrayList<MaintainableArtefactDto>();

        for (T resource : resources) {
            String urn = resource.getUrn();
            try {
                ResourceProcStatusTransitionResult<T> transitionResult = executor.execute(serviceContext, resource, nextProcStatus, forceLatestFinal, operationsByCode);
                outcome.getUpdatedUrns().add(urn);

                // Tolerant contract: success is "it did not throw". Only resources that came back are notified, which leaves the door open to asynchronous transitions that return no resource.
                T updatedResource = transitionResult.getUpdatedResource();
                if (updatedResource != null) {
                    updatedResources.add(updatedResource);
                    if (transitionResult.hasStreamMessageException()) {
                        resourcesWithStreamMessageError.add(updatedResource);
                        addWarning(warnings, transitionResult.getStreamMessageException());
                    }
                }
            } catch (MetamacException e) {
                addFailure(failures, nextProcStatus, urn, e);
            } catch (MetamacWebException e) {
                addFailure(failures, nextProcStatus, urn, e);
            }
        }

        notify(serviceContext, executor, nextProcStatus, updatedResources, resourcesWithStreamMessageError, warnings);

        outcome.setFailuresException(toWebException(failures));
        outcome.setNotificationException(toWebException(warnings));
        return outcome;
    }

    /**
     * Resolves every distinct statistical operation before the loop, so that publishing 50 resources of 3 operations costs 3 REST calls instead of 50. Only needed to publish externally.
     */
    private Map<String, Operation> retrieveOperationsByCode(ServiceContext serviceContext, ResourceProcStatusTransitionExecutor<T> executor, List<T> resources, ProcStatusEnum nextProcStatus,
            MetamacException failures) {

        if (!ProcStatusEnum.EXTERNALLY_PUBLISHED.equals(nextProcStatus)) {
            return Collections.emptyMap();
        }

        Set<String> operationCodes = new HashSet<String>();
        for (T resource : resources) {
            String operationCode = executor.getStatisticalOperationCode(resource);
            if (operationCode != null) {
                operationCodes.add(operationCode);
            }
        }

        try {
            return statisticalOperationsRestInternalFacade.retrieveOperations(serviceContext, operationCodes);
        } catch (MetamacWebException e) {
            // The operations API is unreachable, so no resource can be checked. Report it once and let the loop fail every resource with the "operation not externally published" error.
            addWarning(failures, e);
            return Collections.emptyMap();
        }
    }

    /**
     * One single notice carrying every resource, not one notice per resource: SRM does not target notices by statistical operation, so there is nothing to group by.
     */
    private void notify(ServiceContext serviceContext, ResourceProcStatusTransitionExecutor<T> executor, ProcStatusEnum nextProcStatus, List<MaintainableArtefactDto> updatedResources,
            List<MaintainableArtefactDto> resourcesWithStreamMessageError, MetamacException warnings) {

        if (updatedResources.isEmpty()) {
            return;
        }

        try {
            if (ProcStatusEnum.INTERNALLY_PUBLISHED.equals(nextProcStatus)) {
                noticesRestInternalFacade.createInternalPublicationNotificationForResources(serviceContext, updatedResources, executor.getResourceType());
            } else if (ProcStatusEnum.EXTERNALLY_PUBLISHED.equals(nextProcStatus)) {
                noticesRestInternalFacade.createExternalPublicationNotificationForResources(serviceContext, updatedResources, executor.getResourceType());
            }
        } catch (MetamacWebException e) {
            addWarning(warnings, e);
        }

        if (!resourcesWithStreamMessageError.isEmpty()) {
            try {
                noticesRestInternalFacade.createStreamMessageErrorNotificationForResources(serviceContext, resourcesWithStreamMessageError, executor.getResourceType());
            } catch (MetamacWebException e) {
                addWarning(warnings, e);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------------------
    // ERROR TREE
    // ------------------------------------------------------------------------------------------------------------

    /**
     * Hangs the causes of a failed resource below a parent item that identifies it by its URN.
     * <p>
     * Without this, the errors about mandatory metadata — which carry the metadata name but no URN — are indistinguishable from one another: several identical lines saying "metadata X is required"
     * with no clue about which resource each one belongs to.
     * </p>
     */
    private void addFailure(MetamacException failures, ProcStatusEnum nextProcStatus, String urn, MetamacException thrownException) {
        MetamacExceptionItem parent = createParentExceptionItem(nextProcStatus, urn);

        List<MetamacExceptionItem> causes = null;
        if (thrownException.getPrincipalException() != null) {
            // Keep the principal exception as an intermediate node, so its own items stay below it
            MetamacExceptionItem principalException = thrownException.getPrincipalException();
            principalException.setExceptionItems(thrownException.getExceptionItems());
            causes = new ArrayList<MetamacExceptionItem>();
            causes.add(principalException);
        } else {
            causes = thrownException.getExceptionItems();
        }

        parent.setExceptionItems(causes);
        failures.getExceptionItems().add(parent);
    }

    private void addFailure(MetamacException failures, ProcStatusEnum nextProcStatus, String urn, MetamacWebException thrownException) {
        MetamacExceptionItem parent = createParentExceptionItem(nextProcStatus, urn);
        parent.setExceptionItems(toExceptionItems(thrownException));
        failures.getExceptionItems().add(parent);
    }

    private MetamacExceptionItem createParentExceptionItem(ProcStatusEnum nextProcStatus, String urn) {
        String exceptionCode = getExceptionCode(nextProcStatus);
        MetamacExceptionItem parent = new MetamacExceptionItem();
        parent.setCode(exceptionCode);
        parent.setMessage(getTranslatedMessage(exceptionCode, urn));
        parent.setMessageParameters(new Serializable[]{urn});
        return parent;
    }

    /**
     * Warnings are not grouped by resource: they are reported as they come, at the same level of the tree, and told apart from the failures by their own wording.
     */
    private void addWarning(MetamacException warnings, MetamacWebException thrownException) {
        warnings.getExceptionItems().addAll(toExceptionItems(thrownException));
    }

    private List<MetamacExceptionItem> toExceptionItems(MetamacWebException webException) {
        List<MetamacExceptionItem> items = new ArrayList<MetamacExceptionItem>();
        if (webException.getWebExceptionItems() != null) {
            for (MetamacWebExceptionItem webExceptionItem : webException.getWebExceptionItems()) {
                MetamacExceptionItem item = new MetamacExceptionItem();
                item.setCode(webExceptionItem.getCode());
                item.setMessage(webExceptionItem.getMessage());
                items.add(item);
            }
        }
        return items;
    }

    private MetamacWebException toWebException(MetamacException exception) {
        if (exception.getExceptionItems() == null || exception.getExceptionItems().isEmpty()) {
            return null;
        }
        return WebExceptionUtils.createMetamacWebException(exception);
    }

    protected String getExceptionCode(ProcStatusEnum nextProcStatus) {
        if (ProcStatusEnum.PRODUCTION_VALIDATION.equals(nextProcStatus)) {
            return WebMessageExceptionsConstants.ERROR_SEND_RESOURCE_TO_PRODUCTION_VALIDATION;
        } else if (ProcStatusEnum.DIFFUSION_VALIDATION.equals(nextProcStatus)) {
            return WebMessageExceptionsConstants.ERROR_SEND_RESOURCE_TO_DIFFUSION_VALIDATION;
        } else if (ProcStatusEnum.VALIDATION_REJECTED.equals(nextProcStatus)) {
            return WebMessageExceptionsConstants.ERROR_REJECT_RESOURCE_VALIDATION;
        } else if (ProcStatusEnum.INTERNALLY_PUBLISHED.equals(nextProcStatus)) {
            return WebMessageExceptionsConstants.ERROR_PUBLISH_RESOURCE_INTERNALLY;
        } else if (ProcStatusEnum.EXTERNALLY_PUBLISHED.equals(nextProcStatus)) {
            return WebMessageExceptionsConstants.ERROR_PUBLISH_RESOURCE_EXTERNALLY;
        }
        return null;
    }

    private String getTranslatedMessage(String exceptionCode, Serializable... parameters) {
        Locale locale = ServiceContextUtils.getLocale(ServiceContextHolder.getCurrentServiceContext());
        return webTranslateExceptions.getTranslatedMessage(exceptionCode, locale, parameters);
    }

    /**
     * What happened with a whole bulk request: which resources made it, the tree of failures and the warnings about the ones that made it.
     */
    protected static class BulkProcStatusTransitionOutcome {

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
}
