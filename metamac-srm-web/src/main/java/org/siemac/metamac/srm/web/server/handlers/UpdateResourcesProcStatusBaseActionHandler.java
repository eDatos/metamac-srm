package org.siemac.metamac.srm.web.server.handlers;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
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

        // Pass 2: apply the transition, never stopping at the first failure
        List<T> updatedResources = new ArrayList<T>();
        List<MaintainableArtefactDto> resourcesWithStreamMessageError = new ArrayList<MaintainableArtefactDto>();

        TransitionContext context = new TransitionContext(serviceContext, executor, nextProcStatus, operationsByCode);
        TransitionAccumulators accumulators = new TransitionAccumulators(outcome, failures, warnings, updatedResources, resourcesWithStreamMessageError);

        for (T resource : resources) {
            applyTransition(context, resource, accumulators);
        }

        notify(serviceContext, executor, nextProcStatus, updatedResources, resourcesWithStreamMessageError, warnings);

        outcome.setFailuresException(toWebException(failures));
        outcome.setNotificationException(toWebException(warnings));
        return outcome;
    }

    /**
     * What {@link #applyTransition} needs from the batch and does not change across resources: the request context, the executor for this kind of resource, the transition being applied and the
     * statistical operations already resolved for it.
     */
    private final class TransitionContext {

        private final ServiceContext                          serviceContext;
        private final ResourceProcStatusTransitionExecutor<T> executor;
        private final ProcStatusEnum                          nextProcStatus;
        private final Map<String, Operation>                  operationsByCode;

        private TransitionContext(ServiceContext serviceContext, ResourceProcStatusTransitionExecutor<T> executor, ProcStatusEnum nextProcStatus, Map<String, Operation> operationsByCode) {
            this.serviceContext = serviceContext;
            this.executor = executor;
            this.nextProcStatus = nextProcStatus;
            this.operationsByCode = operationsByCode;
        }
    }

    /**
     * What {@link #applyTransition} fills in as the loop goes: the URNs to report back to the caller and the two trees of the final report.
     */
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

    /**
     * Runs the transition over a single resource and records the outcome in the shared accumulators. Never throws: every exception becomes an entry in {@code failures} instead.
     */
    private void applyTransition(TransitionContext context, T resource, TransitionAccumulators accumulators) {

        String urn = resource.getUrn();
        if (isTemporalVersion(resource)) {
            addFailure(accumulators.failures, context.nextProcStatus, urn, buildTemporalVersionException(urn));
            return;
        }
        try {
            // forceLatestFinal is always null here: it only has an effect on imported resources of a foreign maintainer, and the detail page asks for it one resource at a time. The client leaves
            // those out of the bulk selection, because the question cannot be asked fifty times at once — but that exclusion is client-side only and not re-checked here. Unlike a temporal version,
            // the maintainer of a resource is fixed metadata set at creation, so there is no equivalent risk of the listing going stale between the selection and the click.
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

    /**
     * A temporal version is refused here even though the detail page allows it. Publishing one internally merges the resource into the version it replaces, changes its urn and, when that version
     * was externally published, chains an external publication that nobody asked for. That is a decision to be taken resource by resource, not in a batch of fifty.
     * <p>
     * The client already leaves them out of the selection, but that is a matter of usability: the listing on screen may be stale, and this is the only place where the check is made against the
     * resource as it is right now.
     * </p>
     */
    private boolean isTemporalVersion(T resource) {
        return StringUtils.isNotBlank(resource.getVersionLogic()) && VersionUtil.isTemporalVersion(resource.getVersionLogic());
    }

    private MetamacWebException buildTemporalVersionException(String urn) {
        String exceptionCode = WebMessageExceptionsConstants.MAINTAINABLE_ARTEFACT_ERROR_TEMPORAL_VERSION_IN_BULK;
        return new MetamacWebException(exceptionCode, getTranslatedMessage(exceptionCode, urn));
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

        Map<String, Operation> operationsByCode = new HashMap<String, Operation>();
        for (String operationCode : operationCodes) {
            try {
                operationsByCode.put(operationCode, statisticalOperationsRestInternalFacade.retrieveOperation(serviceContext, operationCode));
            } catch (MetamacWebException e) {
                // One operation that cannot be read must not bring the whole batch down: only the resources of this one are left without it, and they fail on their own. The cause is reported
                // here once because the error each of them gets says that the operation is not externally published, which misleads when the real problem is that it could not be read.
                addWarning(failures, e);
            }
        }
        return operationsByCode;
    }

    /**
     * Notices of the whole batch, never one per resource.
     * <p>
     * How far the publication notice reaches is decided by the executor, because it depends on the kind of resource. The messaging error notice does not: it is the same for everyone, so it stays
     * here, and it goes out as a single notice carrying every resource that failed to be published to the stream.
     * </p>
     */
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

    /**
     * An unchecked exception (a bug, an infrastructure hiccup) must not take the rest of the batch down with it: by the time it reaches here, the transaction of this one resource was already
     * rolled back by Spring on the way out, exactly like a {@link MetamacException} would have been, so continuing with the next resource is just as safe.
     */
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

    /**
     * An unexpected error while sending a notification must not take the batch down with it either: the resources were already transitioned, so this is reported as a warning next to the other
     * notification failures, exactly like {@link #addFailure(MetamacException, ProcStatusEnum, String, RuntimeException)} downgrades one for a resource transition.
     */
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
        return null;
    }

    private String getTranslatedMessage(String exceptionCode, Serializable... parameters) {
        Locale locale = ServiceContextUtils.getLocale(ServiceContextHolder.getCurrentServiceContext());
        return webTranslateExceptions.getTranslatedMessage(exceptionCode, locale, parameters);
    }

}
