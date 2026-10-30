package org.siemac.metamac.srm.web.server.handlers;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.apache.commons.lang.StringUtils;
import org.fornax.cartridges.sculptor.framework.errorhandling.ServiceContext;
import org.siemac.metamac.core.common.exception.MetamacException;
import org.siemac.metamac.core.common.exception.MetamacExceptionItem;
import org.siemac.metamac.core.common.util.ServiceContextUtils;
import org.siemac.metamac.core.common.util.shared.VersionUtil;
import org.siemac.metamac.rest.statistical_operations_internal.v1_0.domain.Operation;
import org.siemac.metamac.srm.core.enume.domain.ProcStatusEnum;
import org.siemac.metamac.srm.core.facade.serviceapi.SrmCoreServiceFacade;
import org.siemac.metamac.srm.web.server.rest.NoticesRestInternalFacade;
import org.siemac.metamac.srm.web.server.rest.StatisticalOperationsRestInternalFacade;
import org.siemac.metamac.srm.web.server.utils.UnexpectedExceptionUtils;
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

// Best effort, not transactional: each resource's service facade call commits on its own, so wrapping this handler in a transaction would throw away every success on the first failure
public abstract class UpdateResourcesProcStatusBaseActionHandler<A extends Action<R>, R extends Result, T extends MaintainableArtefactDto> extends SecurityActionHandler<A, R> {

    @Autowired
    private WebTranslateExceptions                  webTranslateExceptions;

    @Autowired
    private NoticesRestInternalFacade               noticesRestInternalFacade;

    @Autowired
    private StatisticalOperationsRestInternalFacade statisticalOperationsRestInternalFacade;

    @Autowired
    private SrmCoreServiceFacade                    srmCoreServiceFacade;

    public UpdateResourcesProcStatusBaseActionHandler(Class<A> actionType) {
        super(actionType);
    }

    protected abstract ResourceProcStatusTransitionExecutor<T> getExecutor();

    protected BulkOperationOutcome executeTransitions(List<String> urns, ProcStatusEnum nextProcStatus) {

        ServiceContext serviceContext = ServiceContextHolder.getCurrentServiceContext();
        ResourceProcStatusTransitionExecutor<T> executor = getExecutor();

        BulkOperationOutcome outcome = new BulkOperationOutcome();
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
            } catch (RuntimeException e) {
                addFailure(failures, nextProcStatus, urn, e);
            }
        }

        Map<String, Operation> operationsByCode = retrieveOperationsByCode(serviceContext, executor, resources, nextProcStatus, failures);
        String defaultMaintainerUrn = retrieveDefaultMaintainerUrnIfPublishingInternally(serviceContext, resources, nextProcStatus, failures);

        // Pass 2: apply the transition, never stopping at the first failure
        List<T> updatedResources = new ArrayList<T>();
        List<MaintainableArtefactDto> resourcesWithStreamMessageError = new ArrayList<MaintainableArtefactDto>();

        TransitionContext context = new TransitionContext(serviceContext, executor, nextProcStatus, operationsByCode, defaultMaintainerUrn);
        TransitionAccumulators accumulators = new TransitionAccumulators(outcome, failures, warnings, updatedResources, resourcesWithStreamMessageError);

        for (T resource : resources) {
            applyTransition(context, resource, accumulators);
        }

        notify(serviceContext, executor, nextProcStatus, updatedResources, resourcesWithStreamMessageError, warnings);

        outcome.setFailuresException(toWebException(failures));
        outcome.setNotificationException(toWebException(warnings));
        return outcome;
    }

    private final class TransitionContext {

        private final ServiceContext                          serviceContext;
        private final ResourceProcStatusTransitionExecutor<T> executor;
        private final ProcStatusEnum                          nextProcStatus;
        private final Map<String, Operation>                  operationsByCode;
        private final String                                  defaultMaintainerUrn;

        private TransitionContext(ServiceContext serviceContext, ResourceProcStatusTransitionExecutor<T> executor, ProcStatusEnum nextProcStatus, Map<String, Operation> operationsByCode,
                String defaultMaintainerUrn) {
            this.serviceContext = serviceContext;
            this.executor = executor;
            this.nextProcStatus = nextProcStatus;
            this.operationsByCode = operationsByCode;
            this.defaultMaintainerUrn = defaultMaintainerUrn;
        }
    }

    private final class TransitionAccumulators {

        private final BulkOperationOutcome          outcome;
        private final MetamacException              failures;
        private final MetamacException              warnings;
        private final List<T>                       updatedResources;
        private final List<MaintainableArtefactDto> resourcesWithStreamMessageError;

        private TransitionAccumulators(BulkOperationOutcome outcome, MetamacException failures, MetamacException warnings, List<T> updatedResources,
                List<MaintainableArtefactDto> resourcesWithStreamMessageError) {
            this.outcome = outcome;
            this.failures = failures;
            this.warnings = warnings;
            this.updatedResources = updatedResources;
            this.resourcesWithStreamMessageError = resourcesWithStreamMessageError;
        }
    }

    // Never throws: every exception becomes an entry in accumulators.failures instead
    private void applyTransition(TransitionContext context, T resource, TransitionAccumulators accumulators) {

        String urn = resource.getUrn();
        if (isTemporalVersion(resource)) {
            addFailure(accumulators.failures, context.nextProcStatus, urn, buildTemporalVersionException(urn));
            return;
        }
        if (isNonDefaultMaintainerPublishingInternally(context, resource)) {
            addFailure(accumulators.failures, context.nextProcStatus, urn, buildNonDefaultMaintainerException(urn));
            return;
        }
        try {
            // forceLatestFinal is always null: the per-resource decision the detail page asks for an imported artefact (replace the current latest final version or not) has no slot in a bulk request, which is why a foreign-maintainer resource is refused above instead of silently answered "no"
            ResourceProcStatusTransitionResult<T> transitionResult = context.executor.execute(context.serviceContext, resource, context.nextProcStatus, null, context.operationsByCode);
            accumulators.outcome.getUpdatedUrns().add(urn);

            // Tolerant contract: success is "it did not throw". Only resources that came back are notified, which leaves the door open to asynchronous transitions that return no resource.
            T updatedResource = transitionResult.getUpdatedResource();
            if (updatedResource != null) {
                accumulators.updatedResources.add(updatedResource);
                if (transitionResult.hasStreamMessageException()) {
                    accumulators.resourcesWithStreamMessageError.add(updatedResource);
                    addWarning(accumulators.warnings, transitionResult.getStreamMessageException());
                }
            }
        } catch (MetamacException e) {
            addFailure(accumulators.failures, context.nextProcStatus, urn, e);
        } catch (MetamacWebException e) {
            addFailure(accumulators.failures, context.nextProcStatus, urn, e);
        } catch (RuntimeException e) {
            addFailure(accumulators.failures, context.nextProcStatus, urn, e);
        }
    }

    // Refused here even though the detail page allows it: publishing one internally merges it into the version it replaces and may chain an unasked-for external publication, a decision to take one resource at a time, not in a batch of fifty
    private boolean isTemporalVersion(T resource) {
        return StringUtils.isNotBlank(resource.getVersionLogic()) && VersionUtil.isTemporalVersion(resource.getVersionLogic());
    }

    private MetamacWebException buildTemporalVersionException(String urn) {
        String exceptionCode = WebMessageExceptionsConstants.MAINTAINABLE_ARTEFACT_ERROR_TEMPORAL_VERSION_IN_BULK;
        return new MetamacWebException(exceptionCode, getTranslatedMessage(exceptionCode, urn));
    }

    // Only internal publication reads the maintainer: it is the only transition that takes a forceLatestFinal decision (see applyTransition). defaultMaintainerUrn is null when it could not be resolved, in which case nothing is excluded for this reason
    private boolean isNonDefaultMaintainerPublishingInternally(TransitionContext context, T resource) {
        return context.defaultMaintainerUrn != null && ProcStatusEnum.INTERNALLY_PUBLISHED.equals(context.nextProcStatus) && !isDefaultMaintainer(resource, context.defaultMaintainerUrn);
    }

    // No maintainer is treated the same as a foreign one, matching DsdListViewImpl.getExclusionReason on the client
    private boolean isDefaultMaintainer(T resource, String defaultMaintainerUrn) {
        return resource.getMaintainer() != null && defaultMaintainerUrn.equals(resource.getMaintainer().getUrn());
    }

    private MetamacWebException buildNonDefaultMaintainerException(String urn) {
        String exceptionCode = WebMessageExceptionsConstants.MAINTAINABLE_ARTEFACT_ERROR_NON_DEFAULT_MAINTAINER_IN_BULK;
        return new MetamacWebException(exceptionCode, getTranslatedMessage(exceptionCode, urn));
    }

    // Resolved once per batch, and only when it is needed. A failure to read it must not leave every resource unchecked against it: forceLatestFinal is applied blindly to a foreign-maintainer resource otherwise, so a batch that cannot be verified is excluded wholesale instead of silently let through
    private String retrieveDefaultMaintainerUrnIfPublishingInternally(ServiceContext serviceContext, List<T> resources, ProcStatusEnum nextProcStatus, MetamacException failures) {
        if (resources.isEmpty() || !ProcStatusEnum.INTERNALLY_PUBLISHED.equals(nextProcStatus)) {
            return null;
        }
        try {
            return srmCoreServiceFacade.retrieveMaintainerDefault(serviceContext).getUrn();
        } catch (MetamacException e) {
            excludeAllResourcesWithUnreadableDefaultMaintainer(resources, nextProcStatus, WebExceptionUtils.createMetamacWebException(e), failures);
            return null;
        }
    }

    // None of them can be told apart from a foreign-maintainer resource without a default maintainer to compare against, so every resource gets its own failure, with the real cause, and is taken out of the list pass 2 iterates so it never reaches the executor
    private void excludeAllResourcesWithUnreadableDefaultMaintainer(List<T> resources, ProcStatusEnum nextProcStatus, MetamacWebException cause, MetamacException failures) {
        Iterator<T> iterator = resources.iterator();
        while (iterator.hasNext()) {
            T resource = iterator.next();
            addFailure(failures, nextProcStatus, resource.getUrn(), cause);
            iterator.remove();
        }
    }

    // Resolves every distinct statistical operation before the loop, so publishing 50 resources of 3 operations costs 3 REST calls instead of 50; only needed to publish externally.
    // Side effect: a resource whose operation could not be read is removed from `resources`, the same list pass 2 iterates, and given its own failure instead of silently reaching the executor and failing there with the misleading "not externally published" error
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

        Map<String, Operation> operationsByCode = new HashMap<String, Operation>();
        for (String operationCode : operationCodes) {
            try {
                operationsByCode.put(operationCode, statisticalOperationsRestInternalFacade.retrieveOperation(serviceContext, operationCode));
            } catch (MetamacWebException e) {
                excludeResourcesWithUnreadableOperation(resources, executor, operationCode, nextProcStatus, e, failures);
            }
        }
        return operationsByCode;
    }

    // Every resource of an operation that could not be read gets its own failure, with the real cause, and is taken out of the list pass 2 iterates so it never reaches the executor
    private void excludeResourcesWithUnreadableOperation(List<T> resources, ResourceProcStatusTransitionExecutor<T> executor, String operationCode, ProcStatusEnum nextProcStatus,
            MetamacWebException cause, MetamacException failures) {
        Iterator<T> iterator = resources.iterator();
        while (iterator.hasNext()) {
            T resource = iterator.next();
            if (operationCode.equals(executor.getStatisticalOperationCode(resource))) {
                addFailure(failures, nextProcStatus, resource.getUrn(), cause);
                iterator.remove();
            }
        }
    }

    // Notices of the whole batch, never one per resource: the publication notice reach is resource-specific and decided by the executor, the messaging error notice is the same for everyone and stays here
    private void notify(ServiceContext serviceContext, ResourceProcStatusTransitionExecutor<T> executor, ProcStatusEnum nextProcStatus, List<T> updatedResources,
            List<MaintainableArtefactDto> resourcesWithStreamMessageError, MetamacException warnings) {

        if (updatedResources.isEmpty()) {
            return;
        }

        try {
            executor.createPublicationNotification(serviceContext, updatedResources, nextProcStatus);
        } catch (MetamacWebException e) {
            addWarning(warnings, e);
        } catch (RuntimeException e) {
            addWarning(warnings, e);
        }

        if (!resourcesWithStreamMessageError.isEmpty()) {
            try {
                noticesRestInternalFacade.createStreamMessageErrorNotificationForResources(serviceContext, resourcesWithStreamMessageError, executor.getResourceType());
            } catch (MetamacWebException e) {
                addWarning(warnings, e);
            } catch (RuntimeException e) {
                addWarning(warnings, e);
            }
        }
    }

    // Hangs the causes of a failed resource below a parent item identified by its URN; without this, errors about mandatory metadata (which carry the metadata name but no URN) are indistinguishable from one another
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

    // An unchecked exception must not take the rest of the batch down: Spring already rolled back this resource's own transaction on the way out, exactly like a MetamacException would have, so continuing is just as safe
    private void addFailure(MetamacException failures, ProcStatusEnum nextProcStatus, String urn, RuntimeException thrownException) {
        String exceptionCode = WebMessageExceptionsConstants.MAINTAINABLE_ARTEFACT_ERROR_UNEXPECTED_ERROR_IN_BULK;
        String logMessage = "Unexpected error updating the proc status of resource " + urn;
        MetamacWebException unexpectedException = UnexpectedExceptionUtils.logAndWrap(logMessage, thrownException, exceptionCode, getTranslatedMessage(exceptionCode, urn));
        addFailure(failures, nextProcStatus, urn, unexpectedException);
    }

    private MetamacExceptionItem createParentExceptionItem(ProcStatusEnum nextProcStatus, String urn) {
        String exceptionCode = getExceptionCode(nextProcStatus);
        MetamacExceptionItem parent = new MetamacExceptionItem();
        parent.setCode(exceptionCode);
        parent.setMessage(getTranslatedMessage(exceptionCode, urn, nextProcStatus));
        parent.setMessageParameters(new Serializable[]{urn, nextProcStatus});
        return parent;
    }

    // Warnings are not grouped by resource: reported as they come, at the same level of the tree, told apart from the failures only by their own wording
    private void addWarning(MetamacException warnings, MetamacWebException thrownException) {
        warnings.getExceptionItems().addAll(toExceptionItems(thrownException));
    }

    // An unexpected error sending a notification must not take the batch down either: the resources were already transitioned, so it is reported as a warning, same as addFailure(..., RuntimeException) does for a resource transition
    private void addWarning(MetamacException warnings, RuntimeException thrownException) {
        String exceptionCode = WebMessageExceptionsConstants.MAINTAINABLE_ARTEFACT_ERROR_UNEXPECTED_ERROR_SENDING_NOTIFICATION;
        String logMessage = "Unexpected error sending a bulk operation notification";
        MetamacWebException unexpectedException = UnexpectedExceptionUtils.logAndWrap(logMessage, thrownException, exceptionCode, getTranslatedMessage(exceptionCode));
        addWarning(warnings, unexpectedException);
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
        return WebMessageExceptionsConstants.ERROR_UNEXPECTED_PROC_STATUS_REQUESTED;
    }

    private String getTranslatedMessage(String exceptionCode, Serializable... parameters) {
        Locale locale = ServiceContextUtils.getLocale(ServiceContextHolder.getCurrentServiceContext());
        return webTranslateExceptions.getTranslatedMessage(exceptionCode, locale, parameters);
    }

}
